package com.farmsetu.service;

import com.farmsetu.dto.ProductDtos.*;
import com.farmsetu.entity.Address;
import com.farmsetu.entity.FarmerProfile;
import com.farmsetu.entity.Product;
import com.farmsetu.entity.ProductCategory;
import com.farmsetu.entity.User;
import com.farmsetu.entity.enums.ProductStatus;
import com.farmsetu.entity.enums.Role;
import com.farmsetu.entity.enums.UserStatus;
import com.farmsetu.exception.ApiException;
import com.farmsetu.repository.*;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private static final int MAX_RESULTS = 120;

    private final ProductRepository products;
    private final ProductCategoryRepository categories;
    private final AddressRepository addresses;
    private final UserRepository users;
    private final FarmerProfileRepository farmerProfiles;
    private final OrderItemRepository orderItems;
    private final CartItemRepository cartItems;
    private final FileStorageService storage;

    public ProductService(ProductRepository products, ProductCategoryRepository categories,
                          AddressRepository addresses, UserRepository users,
                          FarmerProfileRepository farmerProfiles, OrderItemRepository orderItems,
                          CartItemRepository cartItems, FileStorageService storage) {
        this.products = products;
        this.categories = categories;
        this.addresses = addresses;
        this.users = users;
        this.farmerProfiles = farmerProfiles;
        this.orderItems = orderItems;
        this.cartItems = cartItems;
        this.storage = storage;
    }

    // ------------------------------------------------------------------ pricing helpers

    public static BigDecimal effectivePrice(BigDecimal price, int discountPercent) {
        if (discountPercent <= 0) {
            return price.setScale(2, RoundingMode.HALF_UP);
        }
        return price.multiply(BigDecimal.valueOf(100L - discountPercent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /** What the listing's status really is right now (stock and expiry are checked live). */
    public static String displayStatus(Product p, LocalDate today) {
        if (p.getStatus() == ProductStatus.REMOVED) {
            return "REMOVED";
        }
        if (p.getStatus() == ProductStatus.UNAVAILABLE) {
            return "UNAVAILABLE";
        }
        if (p.getStatus() == ProductStatus.EXPIRED || p.getExpiryDate().isBefore(today)) {
            return "EXPIRED";
        }
        if (p.getAvailableQuantity().signum() <= 0) {
            return "SOLD_OUT";
        }
        return "AVAILABLE";
    }

    public static boolean isPurchasable(Product p, LocalDate today) {
        return "AVAILABLE".equals(displayStatus(p, today)) && p.getFarmer().getStatus() == UserStatus.ACTIVE;
    }

    // ------------------------------------------------------------------ mapping

    private Map<Long, FarmerProfile> profilesFor(Collection<Product> list) {
        Set<Long> ids = list.stream().map(p -> p.getFarmer().getId()).collect(Collectors.toSet());
        Map<Long, FarmerProfile> map = new HashMap<>();
        for (Long id : ids) {
            farmerProfiles.findByUserId(id).ifPresent(fp -> map.put(id, fp));
        }
        return map;
    }

    ProductDto toDto(Product p, Double distanceKm, boolean ownerView, Map<Long, FarmerProfile> profiles, LocalDate today) {
        FarmerProfile fp = profiles.get(p.getFarmer().getId());
        FarmerSummary farmer = new FarmerSummary(p.getFarmer().getId(), p.getFarmer().getFullName(),
                fp == null ? null : fp.getFarmName(),
                fp == null ? BigDecimal.ZERO : fp.getRatingAverage(),
                fp == null ? 0 : fp.getRatingCount());
        long daysLeft = Freshness.daysLeft(p.getExpiryDate(), today);
        return new ProductDto(p.getId(), p.getName(), p.getDescription(), p.getCategory().getId(),
                p.getCategory().getName(),
                p.getImagePath() == null ? null : "/uploads/" + p.getImagePath(),
                p.getAvailableQuantity().stripTrailingZeros().scale() < 0
                        ? p.getAvailableQuantity().setScale(0) : p.getAvailableQuantity().stripTrailingZeros(),
                p.getUnit().name(), p.getUnit().getLabel(), p.getPricePerUnit(), p.getDiscountPercent(),
                effectivePrice(p.getPricePerUnit(), p.getDiscountPercent()), p.getHarvestDate(),
                p.getExpiryDate(), daysLeft, Freshness.level(p.getHarvestDate(), p.getExpiryDate(), today).name(),
                displayStatus(p, today), isPurchasable(p, today), farmer,
                Mappers.address(p.getAddress(), ownerView), distanceKm, p.getRatingAverage(), p.getRatingCount());
    }

    // ------------------------------------------------------------------ public browsing

    @Transactional(readOnly = true)
    public List<ProductDto> search(String q, Long categoryId, BigDecimal minPrice, BigDecimal maxPrice,
                                   String state, String district, String pinCode, String freshness,
                                   Long farmerId, Double lat, Double lon, Double radiusKm, String sort) {
        LocalDate today = LocalDate.now();
        Specification<Product> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("status"), ProductStatus.AVAILABLE));
            ps.add(cb.greaterThan(root.<BigDecimal>get("availableQuantity"), BigDecimal.ZERO));
            ps.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("expiryDate"), today));
            Join<Object, Object> farmerJoin = root.join("farmer");
            ps.add(cb.equal(farmerJoin.get("status"), UserStatus.ACTIVE));
            if (farmerId != null) {
                ps.add(cb.equal(farmerJoin.get("id"), farmerId));
            }
            if (q != null && !q.isBlank()) {
                String like = "%" + escapeLike(q.trim().toLowerCase()) + "%";
                Join<Object, Object> cat = root.join("category");
                ps.add(cb.or(cb.like(cb.lower(root.get("name")), like, '\\'),
                        cb.like(cb.lower(cat.get("name")), like, '\\')));
            }
            if (categoryId != null) {
                ps.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            Join<Object, Object> addr = root.join("address");
            if (state != null && !state.isBlank()) {
                ps.add(cb.equal(cb.lower(addr.get("state")), state.trim().toLowerCase()));
            }
            if (district != null && !district.isBlank()) {
                ps.add(cb.equal(cb.lower(addr.get("district")), district.trim().toLowerCase()));
            }
            if (pinCode != null && !pinCode.isBlank()) {
                ps.add(cb.equal(addr.get("pinCode"), pinCode.trim()));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };

        List<Product> found = products.findAll(spec);
        Map<Long, FarmerProfile> profiles = profilesFor(found);
        boolean hasPoint = lat != null && lon != null;

        List<ProductDto> result = new ArrayList<>();
        for (Product p : found) {
            Double distance = hasPoint
                    ? GeoUtil.distanceKm(p.getAddress().getLatitude(), p.getAddress().getLongitude(), lat, lon)
                    : null;
            ProductDto dto = toDto(p, distance, false, profiles, today);
            if (minPrice != null && dto.effectivePrice().compareTo(minPrice) < 0) {
                continue;
            }
            if (maxPrice != null && dto.effectivePrice().compareTo(maxPrice) > 0) {
                continue;
            }
            if (freshness != null && !freshness.isBlank() && !freshness.equalsIgnoreCase("ALL")
                    && !matchesFreshness(dto.freshness(), freshness)) {
                continue;
            }
            // Radius filter: products without coordinates are excluded rather than guessed at.
            if (hasPoint && radiusKm != null && (distance == null || distance > radiusKm)) {
                continue;
            }
            result.add(dto);
        }

        Comparator<ProductDto> byExpiry = Comparator.comparing(ProductDto::expiryDate).thenComparing(ProductDto::id);
        Comparator<ProductDto> cmp = switch (sort == null ? "expiry" : sort) {
            case "newest" -> Comparator.comparing(ProductDto::id).reversed();
            case "priceAsc" -> Comparator.comparing(ProductDto::effectivePrice).thenComparing(byExpiry);
            case "priceDesc" -> Comparator.comparing(ProductDto::effectivePrice).reversed().thenComparing(byExpiry);
            case "rating" -> Comparator.comparing(ProductDto::ratingAverage).reversed().thenComparing(byExpiry);
            case "distance" -> Comparator.comparing((ProductDto d) -> d.distanceKm() == null ? Double.MAX_VALUE : d.distanceKm())
                    .thenComparing(byExpiry);
            default -> byExpiry;
        };
        result.sort(cmp);
        return result.size() > MAX_RESULTS ? new ArrayList<>(result.subList(0, MAX_RESULTS)) : result;
    }

    /** "SELL_SOON" = approaching expiry or priority sale; otherwise an exact level. */
    private static boolean matchesFreshness(String level, String wanted) {
        if (wanted.equalsIgnoreCase("SELL_SOON")) {
            return level.equals("APPROACHING") || level.equals("PRIORITY_SALE");
        }
        return level.equalsIgnoreCase(wanted);
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** A product page is visible to everyone while the listing is live; hidden listings give 404. */
    @Transactional(readOnly = true)
    public ProductDto publicDetail(Long id, Double lat, Double lon) {
        LocalDate today = LocalDate.now();
        Product p = products.findById(id).orElseThrow(() -> ApiException.notFound("Product not found."));
        if (p.getStatus() == ProductStatus.REMOVED || p.getFarmer().getStatus() != UserStatus.ACTIVE) {
            throw ApiException.notFound("Product not found.");
        }
        Double distance = lat != null && lon != null
                ? GeoUtil.distanceKm(p.getAddress().getLatitude(), p.getAddress().getLongitude(), lat, lon) : null;
        return toDto(p, distance, false, profilesFor(List.of(p)), today);
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> listCategories() {
        return categories.findAll().stream()
                .sorted(Comparator.comparing(ProductCategory::getId))
                .map(c -> new CategoryDto(c.getId(), c.getName(), c.getDefaultShelfLifeDays()))
                .toList();
    }

    @Transactional(readOnly = true)
    public FarmerPublicDto farmerPublic(Long farmerId) {
        User farmer = users.findById(farmerId)
                .filter(u -> u.getRole() == Role.FARMER && u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("Farmer not found."));
        FarmerProfile fp = farmerProfiles.findByUserId(farmerId).orElse(null);
        Address home = addresses.findByUserId(farmerId).stream()
                .sorted((a, b) -> Boolean.compare(b.isDefaultAddress(), a.isDefaultAddress()))
                .findFirst().orElse(null);
        LocalDate today = LocalDate.now();
        long active = products.findByFarmerIdOrderByCreatedAtDesc(farmerId).stream()
                .filter(p -> isPurchasable(p, today)).count();
        return new FarmerPublicDto(farmer.getId(), farmer.getFullName(),
                fp == null ? null : fp.getFarmName(), fp == null ? null : fp.getBio(),
                fp == null ? BigDecimal.ZERO : fp.getRatingAverage(), fp == null ? 0 : fp.getRatingCount(),
                home == null ? null : home.getState(), home == null ? null : home.getDistrict(), active);
    }

    // ------------------------------------------------------------------ farmer operations

    @Transactional(readOnly = true)
    public List<ProductDto> listForFarmer(Long farmerId) {
        LocalDate today = LocalDate.now();
        List<Product> mine = products.findByFarmerIdOrderByCreatedAtDesc(farmerId);
        Map<Long, FarmerProfile> profiles = profilesFor(mine);
        return mine.stream().map(p -> toDto(p, null, true, profiles, today)).toList();
    }

    @Transactional(readOnly = true)
    public ProductDto getForFarmer(Long farmerId, Long productId) {
        Product p = owned(farmerId, productId);
        return toDto(p, null, true, profilesFor(List.of(p)), LocalDate.now());
    }

    @Transactional
    public ProductDto create(Long farmerId, ProductRequest r) {
        Product p = new Product();
        p.setFarmer(users.getReferenceById(farmerId));
        apply(p, farmerId, r);
        p.setStatus(ProductStatus.AVAILABLE);
        Product saved = products.save(p);
        return toDto(saved, null, true, profilesFor(List.of(saved)), LocalDate.now());
    }

    @Transactional
    public ProductDto update(Long farmerId, Long productId, ProductRequest r) {
        Product p = owned(farmerId, productId);
        if (p.getStatus() == ProductStatus.REMOVED) {
            throw ApiException.forbidden("This listing was removed by an administrator and cannot be edited.");
        }
        apply(p, farmerId, r);
        // An expired or sold-out listing becomes live again once valid stock and dates are entered.
        if (p.getStatus() == ProductStatus.EXPIRED || p.getStatus() == ProductStatus.SOLD_OUT) {
            p.setStatus(ProductStatus.AVAILABLE);
        }
        Product saved = products.save(p);
        return toDto(saved, null, true, profilesFor(List.of(saved)), LocalDate.now());
    }

    private void apply(Product p, Long farmerId, ProductRequest r) {
        LocalDate today = LocalDate.now();
        if (r.harvestDate().isAfter(today)) {
            throw ApiException.badRequest("Harvest date cannot be in the future.");
        }
        if (r.expiryDate().isBefore(r.harvestDate())) {
            throw ApiException.badRequest("Expiry date cannot be before the harvest date.");
        }
        if (r.expiryDate().isBefore(today)) {
            throw ApiException.badRequest("Expiry date has already passed. Enter a future expiry date.");
        }
        ProductCategory category = categories.findById(r.categoryId())
                .orElseThrow(() -> ApiException.badRequest("Choose a valid category."));
        Address address = addresses.findByIdAndUserId(r.addressId(), farmerId)
                .orElseThrow(() -> ApiException.badRequest("Choose one of your own saved farm locations."));

        p.setName(r.name().trim());
        p.setDescription(AuthService.blankToNull(r.description()));
        p.setCategory(category);
        p.setAddress(address);
        p.setAvailableQuantity(r.quantity().setScale(3, RoundingMode.HALF_UP));
        p.setUnit(r.unit());
        p.setPricePerUnit(r.pricePerUnit().setScale(2, RoundingMode.HALF_UP));
        p.setHarvestDate(r.harvestDate());
        p.setExpiryDate(r.expiryDate());
        p.setDiscountPercent(r.discountPercent() == null ? 0 : r.discountPercent());
    }

    @Transactional
    public ProductDto uploadImage(Long farmerId, Long productId, MultipartFile file) {
        Product p = owned(farmerId, productId);
        String stored = storage.storeImage(file);
        if (stored == null) {
            throw ApiException.badRequest("Choose an image file to upload.");
        }
        String old = p.getImagePath();
        p.setImagePath(stored);
        Product saved = products.save(p);
        storage.delete(old);
        return toDto(saved, null, true, profilesFor(List.of(saved)), LocalDate.now());
    }

    @Transactional
    public ProductDto setAvailability(Long farmerId, Long productId, boolean available) {
        Product p = owned(farmerId, productId);
        if (p.getStatus() == ProductStatus.REMOVED) {
            throw ApiException.forbidden("This listing was removed by an administrator.");
        }
        if (available) {
            if (p.getExpiryDate().isBefore(LocalDate.now())) {
                throw ApiException.badRequest("This crop has expired. Edit the listing with a new expiry date first.");
            }
            if (p.getAvailableQuantity().signum() <= 0) {
                throw ApiException.badRequest("Stock is zero. Edit the listing and add quantity first.");
            }
            p.setStatus(ProductStatus.AVAILABLE);
        } else {
            p.setStatus(ProductStatus.UNAVAILABLE);
        }
        Product saved = products.save(p);
        return toDto(saved, null, true, profilesFor(List.of(saved)), LocalDate.now());
    }

    @Transactional
    public ProductDto setDiscount(Long farmerId, Long productId, int percent) {
        Product p = owned(farmerId, productId);
        p.setDiscountPercent(percent);
        Product saved = products.save(p);
        return toDto(saved, null, true, profilesFor(List.of(saved)), LocalDate.now());
    }

    @Transactional
    public void delete(Long farmerId, Long productId) {
        Product p = owned(farmerId, productId);
        if (orderItems.existsByProductId(productId)) {
            throw ApiException.conflict("This crop already has orders, so it cannot be deleted. "
                    + "Mark it as unavailable instead.");
        }
        cartItems.deleteByProductId(productId);
        products.delete(p);
        storage.delete(p.getImagePath());
    }

    private Product owned(Long farmerId, Long productId) {
        return products.findByIdAndFarmerId(productId, farmerId)
                .orElseThrow(() -> ApiException.notFound("Product not found."));
    }
}
