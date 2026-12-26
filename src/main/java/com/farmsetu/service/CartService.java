package com.farmsetu.service;

import com.farmsetu.dto.CartDtos.*;
import com.farmsetu.dto.ProductDtos.ProductDto;
import com.farmsetu.entity.Cart;
import com.farmsetu.entity.CartItem;
import com.farmsetu.entity.FarmerProfile;
import com.farmsetu.entity.Product;
import com.farmsetu.exception.ApiException;
import com.farmsetu.repository.CartRepository;
import com.farmsetu.repository.FarmerProfileRepository;
import com.farmsetu.repository.ProductRepository;
import com.farmsetu.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class CartService {

    private final CartRepository carts;
    private final ProductRepository products;
    private final UserRepository users;
    private final FarmerProfileRepository farmerProfiles;
    private final ProductService productService;

    public CartService(CartRepository carts, ProductRepository products, UserRepository users,
                       FarmerProfileRepository farmerProfiles, ProductService productService) {
        this.carts = carts;
        this.products = products;
        this.users = users;
        this.farmerProfiles = farmerProfiles;
        this.productService = productService;
    }

    private Cart cartOf(Long buyerId) {
        return carts.findByBuyerId(buyerId).orElseGet(() -> {
            Cart c = new Cart();
            c.setBuyer(users.getReferenceById(buyerId));
            return carts.save(c);
        });
    }

    @Transactional
    public CartDto get(Long buyerId) {
        return toDto(cartOf(buyerId));
    }

    @Transactional
    public CartDto add(Long buyerId, CartAddRequest req) {
        Cart cart = cartOf(buyerId);
        Product p = products.findById(req.productId())
                .orElseThrow(() -> ApiException.notFound("Product not found."));
        LocalDate today = LocalDate.now();
        if (!ProductService.isPurchasable(p, today)) {
            throw ApiException.badRequest("This product is not available for purchase right now.");
        }
        BigDecimal add = req.quantity().setScale(3, RoundingMode.HALF_UP);
        CartItem existing = cart.getItems().stream()
                .filter(i -> i.getProduct().getId().equals(p.getId())).findFirst().orElse(null);
        BigDecimal total = existing == null ? add : existing.getQuantity().add(add);
        checkQuantity(p, total);
        if (existing == null) {
            CartItem item = new CartItem();
            item.setCart(cart);
            item.setProduct(p);
            item.setQuantity(total);
            cart.getItems().add(item);
        } else {
            existing.setQuantity(total);
        }
        carts.save(cart);
        return toDto(cart);
    }

    @Transactional
    public CartDto update(Long buyerId, Long itemId, BigDecimal quantity) {
        Cart cart = cartOf(buyerId);
        CartItem item = cart.getItems().stream().filter(i -> i.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Cart item not found."));
        BigDecimal q = quantity.setScale(3, RoundingMode.HALF_UP);
        checkQuantity(item.getProduct(), q);
        item.setQuantity(q);
        return toDto(cart);
    }

    @Transactional
    public CartDto remove(Long buyerId, Long itemId) {
        Cart cart = cartOf(buyerId);
        boolean removed = cart.getItems().removeIf(i -> i.getId().equals(itemId));
        if (!removed) {
            throw ApiException.notFound("Cart item not found.");
        }
        return toDto(cart);
    }

    @Transactional
    public void clear(Long buyerId) {
        cartOf(buyerId).getItems().clear();
    }

    private void checkQuantity(Product p, BigDecimal qty) {
        if (qty.signum() <= 0) {
            throw ApiException.badRequest("Quantity must be greater than zero.");
        }
        if (qty.compareTo(p.getAvailableQuantity()) > 0) {
            throw ApiException.badRequest("Only " + p.getAvailableQuantity().stripTrailingZeros().toPlainString()
                    + " " + p.getUnit().getLabel() + " of " + p.getName() + " is available.");
        }
    }

    private CartDto toDto(Cart cart) {
        LocalDate today = LocalDate.now();
        List<Product> list = cart.getItems().stream().map(CartItem::getProduct).toList();
        Map<Long, FarmerProfile> profiles = new HashMap<>();
        for (Product p : list) {
            Long fid = p.getFarmer().getId();
            if (!profiles.containsKey(fid)) {
                farmerProfiles.findByUserId(fid).ifPresent(fp -> profiles.put(fid, fp));
            }
        }
        List<CartItemDto> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        boolean problems = false;
        Set<Long> farmers = new HashSet<>();
        for (CartItem ci : cart.getItems()) {
            Product p = ci.getProduct();
            ProductDto dto = productService.toDto(p, null, false, profiles, today);
            BigDecimal line = dto.effectivePrice().multiply(ci.getQuantity()).setScale(2, RoundingMode.HALF_UP);
            String problem = null;
            if (!dto.purchasable()) {
                problem = "No longer available (" + dto.status().toLowerCase().replace('_', ' ') + ").";
            } else if (ci.getQuantity().compareTo(p.getAvailableQuantity()) > 0) {
                problem = "Only " + dto.availableQuantity().toPlainString() + " " + dto.unitLabel() + " left.";
            }
            if (problem != null) {
                problems = true;
            } else {
                total = total.add(line);
            }
            farmers.add(p.getFarmer().getId());
            items.add(new CartItemDto(ci.getId(), dto, ci.getQuantity().stripTrailingZeros(),
                    dto.effectivePrice(), line, problem));
        }
        return new CartDto(items, total, problems, farmers.size());
    }
}
