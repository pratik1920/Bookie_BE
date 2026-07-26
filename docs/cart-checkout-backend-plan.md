# Cart and Checkout Backend Contract (Source of Truth)

## Phase 1 (Implemented)

All cart and checkout endpoints require JWT auth and resolve buyer identity from the bearer token.

## Endpoints

### Cart

#### GET `/api/cart`
Response:
```json
{
  "sellerId": "string|null",
  "sellerName": "string|null",
  "sellerUniversity": "string|null",
  "items": [
    {
      "listingId": "string",
      "title": "string",
      "author": "string",
      "subject": "string",
      "price": 0,
      "originalPrice": 0,
      "imageUrl": "string",
      "pickupLocation": "string"
    }
  ],
  "totalItems": 0,
  "subtotal": 0,
  "totalSavings": 0
}
```

#### POST `/api/cart/items`
Request:
```json
{
  "listingId": "string"
}
```
Rules:
1. Listing must exist and be `ACTIVE`.
2. Duplicate listing add returns `409 CART_DUPLICATE_ITEM`.
3. Seller mismatch returns `409 CART_SELLER_MISMATCH`.

Response: same payload as `GET /api/cart`.

#### DELETE `/api/cart/items/{listingId}`
Response: `204 No Content`

#### DELETE `/api/cart`
Response: `204 No Content`

### Checkout

#### POST `/api/orders/checkout`
Request:
```json
{
  "sellerId": "string",
  "items": [
    { "listingId": "string" }
  ],
  "payment": {
    "method": "CARD | UPI | CASH",
    "cardHolder": "string",
    "cardNumberLast4": "string",
    "upiId": "string"
  },
  "delivery": {
    "pickupLocation": "string",
    "dropLocation": "string"
  }
}
```

Response:
```json
{
  "orderId": "string",
  "status": "PLACED | PENDING | FAILED",
  "message": "string",
  "pickupLocation": "string",
  "dropLocation": "string"
}
```

## Checkout Behavior

1. Backend revalidates cart and listing set.
2. Backend recomputes subtotal/savings from current listing prices.
3. Backend validates all listings are `ACTIVE` and belong to one seller.
4. Backend validates cart price snapshots; on mismatch returns `CHECKOUT_PRICE_CHANGED`.
5. Backend requires `delivery.pickupLocation` and `delivery.dropLocation` (min 5 chars each); missing/blank values return `400 VALIDATION_ERROR`.
6. Transaction boundary: validate -> create order/order items (with pickup/drop location) -> process payment -> update listing states -> clear cart.
7. On failure, transaction rolls back.

## Delivery / Pickup & Drop Location

1. `book_listings.pickup_location` is required on listing creation and update (seller-provided, min 5 chars).
2. Cart item responses (`GET /api/cart`, `POST /api/cart/items`) include each listing's `pickupLocation` so the frontend can pre-fill checkout without an extra listing lookup.
3. `orders.pickup_location` and `orders.drop_location` are persisted per order from the checkout request's `delivery` object, and returned in the checkout response for confirmation.
4. This data is available for future delivery/ops integrations (e.g. an order-detail endpoint or delivery-agent assignment payload).

## Payment Handling

1. `CARD`: requires `cardHolder` and 4-digit `cardNumberLast4`; order status `PLACED`.
2. `UPI`: requires `upiId`; order status `PLACED`.
3. `CASH`: order status `PENDING`.

## Listing Status Transition

After successful checkout execution (`PLACED` or `PENDING`), purchased listings are marked `SOLD` to prevent re-purchase.

## Error Contract

Error payload:
```json
{
  "code": "STRING_CODE",
  "message": "Human readable message",
  "details": null
}
```

Implemented codes:
1. `CART_SELLER_MISMATCH`
2. `CART_DUPLICATE_ITEM`
3. `LISTING_NOT_ACTIVE`
4. `LISTING_NOT_FOUND`
5. `CHECKOUT_EMPTY_CART`
6. `CHECKOUT_PRICE_CHANGED`
7. `PAYMENT_VALIDATION_FAILED`
8. `CHECKOUT_CART_MISMATCH`
9. `CHECKOUT_SELF_PURCHASE_NOT_ALLOWED`
10. `VALIDATION_ERROR`

