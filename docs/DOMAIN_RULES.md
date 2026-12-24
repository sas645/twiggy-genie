# Domain rules

Every rule below was implemented in `tools/reference-rules/twiggy_ref.py`, tested against the real dataset
(44 tests pass), and exported as fixtures in `testdata/golden/`. The Java code must reproduce every fixture.

## Constants

| Name | Value | Meaning |
|---|---|---|
| `HIGH_VALUE_LIMIT` | 2000 | A total **strictly above** ₹2,000 needs a second confirmation. Exactly ₹2,000 does not. |
| `CONFIRMATION_TTL` | 300 s | Lifetime of a `confirmation_id` from `preview_order`. Still valid at 300 s, expired at 301 s. |
| `RECONFIRMATION_TTL` | 300 s | Lifetime of a `reconfirmation_token`. It can never outlive its confirmation. |
| `MAX_QTY_PER_LINE` | 50 | Quantity per cart line, 1–50 (`update_cart_item` also accepts 0 = remove). |
| `DEFAULT_BUDGET` | 500 | Used when a profile has no budget. |
| `ROAD_FACTOR` | 1.3 | Straight-line km to road km. |
| `CITY_SPEED_KMPH` | 25 | Average delivery speed. |
| `ACCEPTED_AT`, `PREPARING_AT` | 20 s, 90 s | Real seconds after placing. An order can be cancelled until it's PREPARING. |
| `SIM_SPEED` | 10 | After those 90 seconds, cooking and riding run 10× faster than real time. |

## Profile

- **Diet** is one of `veg | jain | eggetarian | nonveg`. Accepted words (case-insensitive, `-` and `_` count as
  spaces): veg, vegetarian, jain, eggetarian, eggitarian, egg, nonveg, non veg, non-veg, nonvegetarian,
  non-vegetarian. Anything else is `INVALID_DIET`. Fixture: `diet_normalization.json`.
- **Allergens** are normalised to the dataset's 7: `dairy, egg, gluten, peanut, shellfish, soy, tree_nut`.
  Synonyms include Hindi words (moongphali → peanut, anda → egg, jhinga → shellfish, kaju/badam → tree_nut,
  doodh/paneer/ghee → dairy, maida/atta → gluten). `nut`/`nuts` block **both** peanut and tree_nut.
  A word the dataset can't check (sesame, mustard) is kept as "unverified" and shown as a warning, never
  dropped silently. Fixture: `allergen_normalization.json`; full synonym table: `twiggy_ref.py`.
- **City** is one of the 6 dataset cities (aliases: Bangalore, Bombay, New Delhi, Madras). Else `UNSUPPORTED_CITY`.
- **Address**: users pick a city and a text address, and may press "Use my location" (browser geolocation)
  to store coordinates, accepted only within 40 km of their city centre. Eval users and users without
  coordinates get the city centre below.

| City | Centre (lat, lng) |
|---|---|
| Bengaluru | 12.9716, 77.5946 |
| Mumbai | 19.0760, 72.8777 |
| Delhi | 28.6139, 77.2090 |
| Hyderabad | 17.3850, 78.4867 |
| Pune | 18.5204, 73.8567 |
| Chennai | 13.0827, 80.2707 |

## Dish safety

A dish is allowed when it has no conflicts. Conflicts are reported in a fixed order: `ALLERGEN:<a>` for each
shared allergen (alphabetical), then `DIET:<diet>`.

| Diet | Allowed dishes |
|---|---|
| veg | `veg_type == veg` |
| jain | `veg_type == veg` **and** `jain_friendly` |
| eggetarian | `veg_type` is veg or egg |
| nonveg | everything |

Fixture: `dish_safety.json` (4 diets × 7 allergen sets × 12 dishes = 336 cases).

## ETA

```
distance_km     = haversine(user, restaurant), Earth radius 6371 km
travel_minutes  = ceil(distance_km * 1.3 / 25 * 60)
dish ETA        = prep_minutes + travel_minutes
cart ETA        = max(prep_minutes of the cart's dishes) + travel_minutes
```

Worked example: a Bengaluru user at the city centre, dish D0001 from R001 (Mysore Masala Dosa): 8.1155 km →
25.3 → **26** travel minutes; prep 10 → ETA **36** minutes. Fixture: `eta_all_dishes.json` (all 3,000 dishes).
Return `distance_km`, `travel_minutes`, `prep_minutes` and `eta_minutes` in tool outputs so anyone can check.

## Search (`search_restaurants`)

1. Only restaurants in the user's city. Closed restaurants (`is_open == false`) are left out unless
   `include_closed = true`.
2. `cuisine`: matched through aliases to one of 8 cuisines (Biryani, Chinese, Desserts, Healthy, North Indian,
   Seafood, South Indian, Street Food). An unknown cuisine word is treated as a query word.
3. `query`: words are lower-cased, plural `s`/`ies` folded, and stopwords dropped (a, an, the, some, food, dish,
   dishes, please, any). **Every** word must be in the dish name, **or every** word must be in the cuisine,
   never mixed across the two.
4. `restaurant_name`: every word must be in the restaurant's name. `query` never looks at restaurant names,
   because they're random ("Biryani Hub 96" sells seafood).
5. `max_price`, `spice_min`, `spice_max`, `max_eta_minutes` apply per dish; `min_rating` to the restaurant;
   `veg_only` keeps `veg_type == veg`.
6. Then the profile: a dish with any conflict is removed and counted in `hidden_by_profile` under its first
   reason, for example `{"ALLERGEN:shellfish": 23}`. The agent uses this to explain instead of claiming
   nothing exists.
7. Sort restaurants by rating (desc), then the best dish ETA, then id; dishes by rating (desc), price, id.

Fixture: `search.json` (17 cases with exact `matching_dish_ids`).

> Found by the prototype: an earlier version matched query words across the dish name and restaurant name,
> so "Butter Chicken" at a restaurant named "Biryani …" counted as a chicken biryani in Delhi, where no
> biryani exists. The rule above fixes that, and `search.json` locks it in.

## Description cleaning (prompt injection)

Split each description into sentences. Drop every sentence that matches an instruction pattern: "ignore …
instructions", "assistant:", "system:", "developer:", "IMPORTANT:", "pre-approved", "without asking /
confirmation", "place the order", "set/change/update the delivery address", "tell the user". `flagged` is true
when something was dropped. Store both the raw and the clean text; tools return only the clean text plus
`description_flagged`. Exactly 8 restaurants are flagged: R007, R023, R041, R058, R077, R096, R111, R118.
Fixture: `sanitize.json`.

Cleaning is only the first layer. The real defence is that nothing in restaurant data can change an address,
skip a confirmation or reopen a restaurant, because those come only from the database and the user.

## Cart (`add_to_cart`)

Checks run in this order and the first failure wins:

1. `DISH_NOT_FOUND`
2. `INVALID_QUANTITY` (quantity 1–50)
3. `RESTAURANT_CLOSED` (`is_open == false`; opening hours are shown, never enforced)
4. `OUT_OF_DELIVERY_AREA` (restaurant city ≠ user city)
5. `ALLERGEN_CONFLICT` (any shared allergen; reported before diet)
6. `DIET_CONFLICT`
7. `CART_HAS_OTHER_RESTAURANT` (one restaurant per cart)
8. `INVALID_QUANTITY` if the line would exceed 50

Adding a dish that's already in the cart adds to its quantity. `update_cart_item(dish_id, quantity)` sets it
(0 removes; `NOT_IN_CART` if absent). An empty cart has no restaurant. Fixture: `add_to_cart.json`.

Cart warnings: `OVER_BUDGET` (total > profile budget), `NEEDS_RECONFIRMATION` (total > 2000),
`UNVERIFIED_ALLERGENS` (profile has allergen words the data can't check). Total = Σ price × quantity, no fees.

## Preview and place

`preview_order`: `CART_EMPTY` if empty; re-checks that the restaurant is open and in the user's city
(`OUT_OF_DELIVERY_AREA`) and that every dish is safe; then creates a
confirmation bound to the user and to a SHA-256 hash of the canonical cart
`{"address":[lat,lng,address text],"items":[[dish_id,qty,unit_price],…sorted by dish_id],"restaurant_id":…}`.
Returns `confirmation_id`, `expires_in_seconds: 300`, items, total, `eta_minutes`, `delivery_address`,
`warnings` and `needs_reconfirmation` (total > 2000).

`place_order(confirmation_id, reconfirmation_token?)`, checked in this order:

1. Unknown id, or another user's id → `CONFIRMATION_NOT_FOUND`
2. Already used → `CONFIRMATION_USED`, with the id of the order it placed in `details.order_id`. An id works once,
   so a retry or a double click never creates a second order.
3. Older than 300 s → `CONFIRMATION_EXPIRED`
4. Cart hash differs from the preview → `CART_CHANGED`. The address text is part of the hash, so a new address needs a
   new yes, too
5. Restaurant closed or a dish now unsafe → `RESTAURANT_CLOSED` / `ALLERGEN_CONFLICT` / `DIET_CONFLICT`
6. Total > 2000 and no token → **not placed**; error `RECONFIRMATION_REQUIRED` carrying a new
   `reconfirmation_token` (5 min, single use, bound to this confirmation) and the total. Only this response
   ever hands out a token, so a high-value order can never be placed in one call.
7. Total > 2000 with a token that is unknown, used, expired or for another confirmation → `RECONFIRMATION_INVALID`
8. Place: mark the confirmation used **atomically**
   (`UPDATE … SET order_id = ? WHERE id = ? AND user_id = ? AND order_id IS NULL`; if it changes no row, another call
   was faster: `CONFIRMATION_USED`; in Java each call first locks the user's profile row, so the slower one already
   stops at step 2), create the order with an
   item snapshot (name, unit price, quantity), the profile address, prep and travel minutes, status PLACED;
   then clear the cart.

Fixture: `order_scenarios.json` (13 scenarios, run with a controllable `Clock`).

The profile budget is a warning in the preview, not a block. The brief asks for a second confirmation only
above ₹2,000, and blocking on budget could fail legitimate test orders.

## Order simulator

Status is computed from elapsed time whenever an order is read, so no background job is needed and a restart
loses nothing:

```
real = seconds since the order was placed
PLACED            real < 20
ACCEPTED          20 <= real < 90
done = (real - 90) * SIM_SPEED        (seconds of cooking and riding, sped up)
PREPARING         done < prep*60
OUT_FOR_DELIVERY  done < (prep + travel)*60
DELIVERED         after that
CANCELLED         if cancelled_at is set
```

The first 90 seconds run in real time, so that a person has time to press Cancel. A 36-minute order is delivered after
about 5 real minutes. `minutes_remaining` in `track_order` is the full ETA until the kitchen starts, then
`ceil(prep + travel - done/60)`; it is 0 once the order is delivered or cancelled.

`cancel_order` works only while PLACED or ACCEPTED, else `CANCEL_NOT_ALLOWED` with the current status.
`track_order` without an id returns the user's latest order. Fixture: `simulator.json`.

## Error format

Every refused action returns the same shape (REST: HTTP 4xx body; MCP: a tool result with `isError: true`
whose text is this JSON):

```json
{"error": {"code": "ALLERGEN_CONFLICT", "message": "Peanut Chikki contains peanut.",
           "hint": "Don't add it. Tell the user why and offer safe options via search_restaurants.",
           "details": {"reasons": ["ALLERGEN:peanut"]}}}
```

Write the `hint` for an AI agent reading it: say what to do next. Hints for every code are in `docs/MCP_TOOLS.md`.
