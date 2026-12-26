/* FarmSetu - reusable HTML builders for products, ratings and orders. */
(function (global) {
  'use strict';
  const { esc, money, qty, dateFmt, dateTimeFmt } = global.FS;

  const EMOJI = [['leafy', '🥬'], ['vegetable', '🍅'], ['fruit', '🍌'], ['root', '🥔'], ['grain', '🌾'], ['pulse', '🫘'], ['spice', '🌶️']];
  const emojiFor = (category) => {
    const c = String(category || '').toLowerCase();
    const hit = EMOJI.find(([k]) => c.includes(k));
    return hit ? hit[1] : '🌱';
  };

  function stars(avg, count) {
    const n = Number(count || 0);
    if (!n) return '<span class="rating-text">No reviews yet</span>';
    const rounded = Math.round(Number(avg));
    let s = '';
    for (let i = 1; i <= 5; i++) s += i <= rounded ? '★' : '<span class="off">★</span>';
    return '<span class="stars" role="img" aria-label="' + Number(avg).toFixed(1) + ' out of 5">' + s + '</span><span class="rating-text">' + Number(avg).toFixed(1) + ' (' + n + ')</span>';
  }

  function daysText(p) {
    if (p.daysLeft < 0) return 'Expired';
    if (p.daysLeft === 0) return 'Expires today';
    if (p.daysLeft === 1) return '1 day left';
    return p.daysLeft + ' days left';
  }

  function freshnessBadge(p) {
    switch (p.freshness) {
      case 'FRESH': return '<span class="badge fresh">🌿 Fresh · ' + esc(daysText(p)) + '</span>';
      case 'APPROACHING': return '<span class="badge soon">⏳ ' + esc(daysText(p)) + '</span>';
      case 'PRIORITY_SALE': return '<span class="badge urgent">🔥 Sell soon · ' + esc(daysText(p)) + '</span>';
      default: return '<span class="badge expired">Expired</span>';
    }
  }

  function listingStatusBadge(status) {
    const map = { AVAILABLE: ['ok', 'Available'], UNAVAILABLE: ['neutral', 'Switched off'], SOLD_OUT: ['soon', 'Sold out'], EXPIRED: ['expired', 'Expired'], REMOVED: ['bad', 'Removed by admin'] };
    const [cls, text] = map[status] || ['neutral', status];
    return '<span class="badge ' + cls + '">' + esc(text) + '</span>';
  }

  function meterHtml(p) {
    // share of shelf life that is left
    const total = Math.max(1, Math.round((new Date(p.expiryDate) - new Date(p.harvestDate)) / 86400000));
    const pct = Math.max(0, Math.min(100, Math.round((p.daysLeft / total) * 100)));
    const cls = p.freshness === 'FRESH' ? '' : p.freshness === 'APPROACHING' ? 'soon' : p.freshness === 'PRIORITY_SALE' ? 'urgent' : 'expired';
    return '<div class="meter ' + cls + '" role="img" aria-label="' + pct + '% of shelf life left"><span style="width:' + pct + '%"></span></div>';
  }

  function priceHtml(p) {
    const old = p.discountPercent > 0 ? '<del>' + money(p.pricePerUnit) + '</del>' : '';
    return '<span class="price">' + old + money(p.effectivePrice) + '<small>/' + esc(p.unitLabel) + '</small></span>';
  }

  function thumbHtml(p) {
    return p.imageUrl
      ? '<img src="' + esc(p.imageUrl) + '" alt="' + esc(p.name) + '" loading="lazy">'
      : '<div class="thumb-placeholder" aria-hidden="true">' + emojiFor(p.categoryName) + '</div>';
  }

  function locationText(p) {
    const l = p.location;
    if (!l) return '';
    return [l.village, l.district, l.state].filter(Boolean).map(esc).join(', ');
  }

  /** Short place line for cards: "Village, District" plus the distance when it is known. */
  function shortPlace(p) {
    const l = p.location || {};
    const place = [l.village, l.district].filter(Boolean).join(', ') || l.state || '';
    return esc(place) + (p.distanceKm != null ? ' · ≈ ' + esc(String(p.distanceKm)) + ' km' : '');
  }

  /** Buyer-facing crop card. Every card has the same size: fixed photo ratio, clamped text, footer pinned to the bottom. */
  function productCard(p) {
    const farmerName = p.farmer.farmName || p.farmer.name;
    return '<article class="product-card">' +
      '<div class="thumb">' + thumbHtml(p) + (p.purchasable ? freshnessBadge(p) : listingStatusBadge(p.status)) +
      (p.discountPercent > 0 ? '<span class="discount-tag">' + p.discountPercent + '% off</span>' : '') + '</div>' +
      '<div class="body">' +
      '<h3><a href="/product.html?id=' + p.id + '" title="' + esc(p.name) + '">' + esc(p.name) + '</a></h3>' +
      '<div class="meta">' + esc(p.categoryName) + ' · <a href="/farmer-profile.html?id=' + p.farmer.id + '">' + esc(farmerName) + '</a></div>' +
      '<div class="meta">📍 ' + shortPlace(p) + '</div>' +
      '<div class="rating-row">' + stars(p.ratingAverage, p.ratingCount) + '</div>' +
      '<div class="price-row">' + priceHtml(p) + '</div>' +
      '<div class="foot"><span class="muted">' + qty(p.availableQuantity) + ' ' + esc(p.unitLabel) + ' left</span><strong>View details →</strong></div>' +
      '</div></article>';
  }

  /** Farmer-facing crop card for "My crops": same photo size as the buyer card, plus status, stock and action buttons. */
  function cropManageCard(p) {
    const removed = p.status === 'REMOVED';
    const off = p.status !== 'AVAILABLE';
    return '<article class="product-card crop-card' + (off ? ' is-off' : '') + '" data-id="' + p.id + '">' +
      '<div class="thumb">' + thumbHtml(p) + listingStatusBadge(p.status) +
      (p.discountPercent > 0 ? '<span class="discount-tag">' + p.discountPercent + '% off</span>' : '') + '</div>' +
      '<div class="body">' +
      '<h3 title="' + esc(p.name) + '">' + esc(p.name) + '</h3>' +
      '<div class="meta">' + esc(p.categoryName) + ' · ' + (p.ratingCount ? '⭐ ' + Number(p.ratingAverage).toFixed(1) + ' (' + p.ratingCount + ')' : 'no reviews yet') + '</div>' +
      '<div class="price-row">' + priceHtml(p) + '</div>' +
      '<div class="stock-line"><span>In stock</span><strong>' + qty(p.availableQuantity) + ' ' + esc(p.unitLabel) + '</strong></div>' +
      '<div>' + freshnessBadge(p) + '</div>' +
      meterHtml(p) +
      '<div class="small muted">Expires ' + esc(dateFmt(p.expiryDate)) + '</div>' +
      (removed ? '<div class="small muted" style="margin-top:auto">Removed by admin. Contact admin.</div>' :
        '<div class="actions">' +
          '<a class="btn btn-ghost btn-sm" href="/farmer/add-product.html?id=' + p.id + '">Edit</a>' +
          '<button class="btn btn-gold btn-sm" data-act="discount">Discount</button>' +
          '<button class="btn btn-ghost btn-sm" data-act="toggle">' + (p.status === 'UNAVAILABLE' ? 'Switch on' : 'Switch off') + '</button>' +
          '<button class="btn btn-danger btn-sm" data-act="delete">Delete</button>' +
        '</div>') +
      '</div></article>';
  }

  const ORDER_CLASS = {
    PENDING: 'info', ACCEPTED: 'ok', PROCESSING: 'info', READY_FOR_PICKUP: 'soon', OUT_FOR_DELIVERY: 'info',
    DELIVERED: 'ok', REJECTED: 'bad', CANCELLED: 'bad',
  };
  function orderBadge(o) {
    let html = '<span class="badge ' + (ORDER_CLASS[o.status] || 'neutral') + '">' + esc(global.FS.label(o.status)) + '</span>';
    if (o.cancelRequested) html += ' <span class="badge soon">Cancellation requested</span>';
    if (o.autoCancelled) html += ' <span class="badge neutral">No reply in time</span>';
    return html;
  }

  /** A farmer's delivery terms as small badges, e.g. "Delivery ₹40 · free above ₹1,000", "Min. order ₹300 for delivery". */
  function deliveryTermsHtml(t) {
    if (!t) return '';
    const fee = Number(t.deliveryFee || 0), min = Number(t.minOrderAmount || 0);
    const chips = [];
    chips.push(fee > 0
      ? 'Delivery ' + money(fee) + (t.freeDeliveryAbove != null ? ' · free above ' + money(t.freeDeliveryAbove) : '')
      : 'Free delivery');
    if (min > 0) chips.push('Min. order ' + money(min) + ' for delivery');
    if (t.maxDeliveryKm) chips.push('Delivers up to ' + t.maxDeliveryKm + ' km');
    chips.push('Pickup is always free');
    return '<div class="terms">' + chips.map((c) => '<span class="badge neutral">' + esc(c) + '</span>').join('') + '</div>';
  }

  /** The sentence for a quote line that cannot go ahead, written with ₹ like the rest of the screens. */
  function quoteProblemText(l) {
    if (l.problem === 'OUT_OF_RANGE') {
      return l.farmerName + ' delivers up to ' + l.maxDeliveryKm + ' km, and your address is about ' + l.distanceKm + ' km away. Choose pickup or a closer address.';
    }
    if (l.problem === 'BELOW_MINIMUM') {
      return l.farmerName + ' delivers orders of ' + money(l.minOrderAmount) + ' or more. Add ' + money(l.shortfall) + ' more, or choose pickup.';
    }
    return l.problemText || 'This order cannot be delivered.';
  }

  /**
   * One farmer's part of the cart as the server priced it (QuoteLine). type is FARMER_DELIVERY or BUYER_PICKUP.
   * Shows the delivery fee, what is missing for the farmer's minimum, and how far away the farm is.
   */
  function quoteFarmerHtml(l, type, itemsHtml) {
    const delivery = type === 'FARMER_DELIVERY';
    const fee = Number(l.deliveryFee || 0);
    let feeCell;
    if (!delivery) feeCell = '<span class="free">Pickup · no fee</span>';
    else if (fee > 0) feeCell = money(fee) + (l.freeDeliveryAbove != null ? ' <span class="small muted">(free above ' + money(l.freeDeliveryAbove) + ')</span>' : '');
    else feeCell = '<span class="free">Free</span>';

    let h = '<div class="quote-farmer' + (l.problem ? ' problem' : '') + '"><header><strong>' + esc(l.farmerName) + '</strong><span>' + money(l.subtotal) + '</span></header>' + (itemsHtml || '') +
      '<div class="price-lines"><div><span>' + (delivery ? 'Delivery' : 'Collect from farm') + '</span><span>' + feeCell + '</span></div></div>';
    if (delivery && l.distanceKm != null) {
      h += '<div class="small muted" style="margin-top:6px">About ' + esc(String(l.distanceKm)) + ' km from the farm' + (l.maxDeliveryKm ? ' (limit ' + esc(String(l.maxDeliveryKm)) + ' km)' : '') + '</div>';
    }
    if (l.problem) {
      h += '<div class="why">' + esc(quoteProblemText(l)) + '</div>';
    } else if (delivery && fee > 0 && l.freeDeliveryAbove != null && Number(l.freeDeliveryAbove) > Number(l.subtotal)) {
      h += '<div class="hint-line">Add ' + money(Number(l.freeDeliveryAbove) - Number(l.subtotal)) + ' more for free delivery</div>';
    }
    return h + '</div>';
  }

  /** Items / delivery / total for an order, as the farmer will collect it in cash. */
  function priceLines(o) {
    const fee = Number(o.deliveryFee || 0);
    let h = '<div class="price-lines"><div><span>Items</span><span>' + money(o.subtotal != null ? o.subtotal : o.totalAmount) + '</span></div>';
    if (o.deliveryType === 'FARMER_DELIVERY') {
      h += '<div><span>Delivery</span><span class="' + (fee > 0 ? '' : 'free') + '">' + (fee > 0 ? money(fee) : 'Free') + '</span></div>';
    }
    return h + '<div class="total"><span>Total (cash on delivery)</span><span>' + money(o.totalAmount) + '</span></div></div>';
  }

  /**
   * Notice for a PENDING order: tells the farmer how long is left to answer, and the buyer that an
   * unanswered order is cancelled on its own. Empty for every other status.
   */
  function replyByHtml(o, role) {
    if (o.status !== 'PENDING' || !o.respondBy) return '';
    const left = global.FS.timeLeft(o.respondBy);
    const when = esc(dateTimeFmt(o.respondBy));
    if (role === 'FARMER') {
      const urgent = new Date(o.respondBy).getTime() - Date.now() < 3 * 3600 * 1000;
      return '<div class="alert ' + (urgent ? 'warn' : 'info') + '">⏰ Please accept or reject this order within <strong>' + esc(left) +
        '</strong> (by ' + when + '). After that it is cancelled automatically so the stock can go to another buyer.</div>';
    }
    return '<div class="alert info">⏳ The farmer has until <strong>' + when + '</strong> to reply (about ' + esc(left) +
      ' left). If there is no answer, the order is cancelled automatically and you are not charged.</div>';
  }
  function paymentBadge(pay) {
    if (!pay) return '';
    return '<span class="badge ' + (pay.status === 'PAID' ? 'ok' : 'soon') + '">' + (pay.status === 'PAID' ? 'COD · Paid' : 'COD · Payment pending') + '</span>';
  }

  /** Quick quantity buttons that suit the buyer's category (individuals buy a little, wholesalers a lot). */
  function quantityPresets(category, unit) {
    const table = {
      KG: { INDIVIDUAL: [1, 2, 5], RETAILER: [25, 50, 100], HOTEL_RESTAURANT: [20, 50, 100], WHOLESALER: [500, 1000, 2000] },
      QUINTAL: { INDIVIDUAL: [0.05, 0.1, 0.25], RETAILER: [0.5, 1, 2], HOTEL_RESTAURANT: [0.5, 1, 2], WHOLESALER: [5, 10, 20] },
      TONNE: { INDIVIDUAL: [0.005, 0.01, 0.025], RETAILER: [0.05, 0.1, 0.2], HOTEL_RESTAURANT: [0.05, 0.1, 0.2], WHOLESALER: [0.5, 1, 2] },
    };
    return ((table[unit] || table.KG)[category]) || (table[unit] || table.KG).INDIVIDUAL;
  }

  const BUYER_TYPES = {
    INDIVIDUAL: 'Individual / Household', RETAILER: 'Retail Shop Owner', HOTEL_RESTAURANT: 'Hotel / Restaurant', WHOLESALER: 'Wholesaler',
  };

  function emptyState(icon, title, text, actionHtml) {
    return '<div class="empty"><span class="big" aria-hidden="true">' + icon + '</span><h3>' + esc(title) + '</h3><p>' + esc(text || '') + '</p>' + (actionHtml || '') + '</div>';
  }

  function skeletons(n) {
    return '<div class="products-grid">' + Array.from({ length: n || 4 }, () => '<div class="skeleton" style="min-height:280px"></div>').join('') + '</div>';
  }

  function addressText(a, withLine) {
    if (!a) return '';
    const parts = [withLine ? a.addressLine : null, a.village, a.mandal, a.district, a.state, a.pinCode].filter(Boolean);
    return parts.map(esc).join(', ');
  }

  global.C = {
    emojiFor, stars, freshnessBadge, listingStatusBadge, meterHtml, priceHtml, thumbHtml, productCard, orderBadge,
    paymentBadge, quantityPresets, cropManageCard, shortPlace, BUYER_TYPES, emptyState, skeletons, addressText, daysText, locationText,
    deliveryTermsHtml, priceLines, replyByHtml, quoteFarmerHtml,
  };
})(window);
