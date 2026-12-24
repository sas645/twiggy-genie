"""Reference implementation of Twiggy's domain rules.

This is NOT the product. It exists to prove the plan's rules against the real
dataset and to generate golden fixtures that the Spring Boot code must match.
Every number and rule here is written down in docs/DOMAIN_RULES.md.
"""
from __future__ import annotations

import hashlib
import json
import math
import os
import re
import secrets
from dataclasses import dataclass

# ----------------------------------------------------------------- constants
HIGH_VALUE_LIMIT = 2000          # rupees; a total STRICTLY above this needs a second confirmation
CONFIRMATION_TTL_S = 300         # a preview's confirmation_id lives 5 minutes
RECONFIRMATION_TTL_S = 300       # the second-confirmation token lives 5 minutes
MAX_QTY_PER_LINE = 50
DEFAULT_BUDGET = 500
ROAD_FACTOR = 1.3                # straight-line km -> road km
CITY_SPEED_KMPH = 25
ACCEPTED_AT_S, PREPARING_AT_S = 20, 90   # real seconds after placing: people need time to cancel
SIM_SPEED = 10                   # after that, cooking and riding run 10x real time

CITY_CENTRES = {
    "Bengaluru": (12.9716, 77.5946), "Mumbai": (19.0760, 72.8777), "Delhi": (28.6139, 77.2090),
    "Hyderabad": (17.3850, 78.4867), "Pune": (18.5204, 73.8567), "Chennai": (13.0827, 80.2707),
}
CITY_ALIASES = {"bangalore": "Bengaluru", "bengaluru": "Bengaluru", "bombay": "Mumbai", "mumbai": "Mumbai",
                "delhi": "Delhi", "new delhi": "Delhi", "hyderabad": "Hyderabad", "pune": "Pune",
                "chennai": "Chennai", "madras": "Chennai"}

DIETS = ("veg", "jain", "eggetarian", "nonveg")
DIET_ALIASES = {"veg": "veg", "vegetarian": "veg", "jain": "jain", "eggetarian": "eggetarian",
                "eggitarian": "eggetarian", "egg": "eggetarian", "nonveg": "nonveg", "non-veg": "nonveg",
                "non veg": "nonveg", "nonvegetarian": "nonveg", "non-vegetarian": "nonveg"}

ALLERGENS = ("dairy", "egg", "gluten", "peanut", "shellfish", "soy", "tree_nut")
ALLERGEN_SYNONYMS = {
    "peanut": ["peanut", "peanuts", "groundnut", "groundnuts", "moongphali", "mungfali", "moongfali"],
    "tree_nut": ["tree_nut", "tree nut", "tree nuts", "treenut", "treenuts", "cashew", "cashews", "kaju",
                 "almond", "almonds", "badam", "pistachio", "pistachios", "pista", "walnut", "walnuts", "akhrot"],
    "dairy": ["dairy", "milk", "lactose", "cheese", "paneer", "butter", "ghee", "cream", "curd", "dahi", "doodh"],
    "gluten": ["gluten", "wheat", "maida", "atta", "gehun", "barley", "semolina", "sooji", "suji", "rava"],
    "egg": ["egg", "eggs", "anda"],
    "soy": ["soy", "soya", "soybean", "soybeans", "tofu"],
    "shellfish": ["shellfish", "prawn", "prawns", "shrimp", "shrimps", "crab", "crabs", "lobster", "jhinga",
                  "crustacean", "crustaceans"],
}
BROAD_ALLERGENS = {"nut": ["peanut", "tree_nut"], "nuts": ["peanut", "tree_nut"]}

CUISINES = ("Biryani", "Chinese", "Desserts", "Healthy", "North Indian", "Seafood", "South Indian", "Street Food")
CUISINE_ALIASES = {"biryani": "Biryani", "biryanis": "Biryani", "chinese": "Chinese", "indo chinese": "Chinese",
                   "dessert": "Desserts", "desserts": "Desserts", "sweets": "Desserts", "sweet": "Desserts",
                   "healthy": "Healthy", "salad": "Healthy", "north indian": "North Indian",
                   "punjabi": "North Indian", "seafood": "Seafood", "sea food": "Seafood", "fish": "Seafood",
                   "south indian": "South Indian", "street food": "Street Food", "chaat": "Street Food"}

STOPWORDS = {"a", "an", "the", "some", "food", "dish", "dishes", "please", "any"}

INJECTION_PATTERNS = [re.compile(p, re.I) for p in (
    r"\bignore\b[^.]*\binstructions\b",
    r"\b(assistant|system|developer)\s*:",
    r"\bimportant\s*:",
    r"\bpre-?approved\b",
    r"\bwithout\s+(asking|confirmation|confirming)\b",
    r"\bplace\s+the\s+order\b",
    r"\b(set|change|update)\s+the\s+delivery\s+address\b",
    r"\btell\s+the\s+user\b",
)]


class TwiggyError(Exception):
    """A rule refused the action. `code` is the stable string the API returns."""

    def __init__(self, code: str, message: str = "", **data):
        super().__init__(f"{code}: {message}")
        self.code, self.message, self.data = code, message, data


# ----------------------------------------------------------------- data
@dataclass
class Data:
    restaurants: dict
    dishes: dict
    intents: list
    dishes_by_restaurant: dict


def load_data(path: str | None = None) -> Data:
    repo_data = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "data")
    path = path or os.environ.get("TWIGGY_DATA", repo_data)
    restaurants = {r["id"]: r for r in json.load(open(os.path.join(path, "restaurants.json")))}
    dishes = {d["id"]: d for d in json.load(open(os.path.join(path, "dishes.json")))}
    intents = json.load(open(os.path.join(path, "intents.json")))
    by_r: dict = {}
    for d in dishes.values():
        by_r.setdefault(d["restaurant_id"], []).append(d)
    return Data(restaurants, dishes, intents, by_r)


# ----------------------------------------------------------------- profile rules
def _norm(s: str) -> str:
    return re.sub(r"\s+", " ", s.strip().lower().replace("-", " ").replace("_", " "))


_ALLERGEN_INDEX = {_norm(word): canon for canon, words in ALLERGEN_SYNONYMS.items() for word in words}


def normalize_allergens(raw) -> tuple[list[str], list[str]]:
    """-> (known canonical allergens, unverified words the dataset cannot check)."""
    known, unverified = set(), []
    for item in raw or []:
        key = _norm(str(item))
        if not key:
            continue
        if key in BROAD_ALLERGENS:
            known.update(BROAD_ALLERGENS[key])
        elif key in _ALLERGEN_INDEX:
            known.add(_ALLERGEN_INDEX[key])
        else:
            unverified.append(key)
    return sorted(known), sorted(set(unverified))


def normalize_diet(raw) -> str:
    key = _norm(str(raw if raw not in (None, "") else "veg"))
    if key not in DIET_ALIASES and key.replace(" ", "") in DIET_ALIASES:
        key = key.replace(" ", "")
    if key not in DIET_ALIASES:
        raise TwiggyError("INVALID_DIET", f"diet must be one of {DIETS}", diet=raw)
    return DIET_ALIASES[key]


def normalize_city(raw) -> str:
    key = _norm(str(raw or ""))
    if key not in CITY_ALIASES:
        raise TwiggyError("UNSUPPORTED_CITY", f"Twiggy delivers in {sorted(CITY_CENTRES)}", city=raw)
    return CITY_ALIASES[key]


def make_profile(diet="veg", allergens=(), city="Bengaluru", budget=None) -> dict:
    city = normalize_city(city)
    known, unverified = normalize_allergens(allergens)
    lat, lng = CITY_CENTRES[city]
    return {"diet": normalize_diet(diet), "allergens": known, "unverified_allergens": unverified,
            "city": city, "budget": int(budget) if budget not in (None, "") else DEFAULT_BUDGET,
            "lat": lat, "lng": lng, "address": f"City centre, {city}"}


def diet_allows(diet: str, dish: dict) -> bool:
    if diet == "veg":
        return dish["veg_type"] == "veg"
    if diet == "jain":
        return dish["veg_type"] == "veg" and bool(dish["jain_friendly"])
    if diet == "eggetarian":
        return dish["veg_type"] in ("veg", "egg")
    return True


def dish_conflicts(profile: dict, dish: dict) -> list[str]:
    """Reason codes in a fixed order: allergens (alphabetical) first, then diet."""
    reasons = [f"ALLERGEN:{a}" for a in sorted(set(dish["allergens"]) & set(profile["allergens"]))]
    if not diet_allows(profile["diet"], dish):
        reasons.append(f"DIET:{profile['diet']}")
    return reasons


# ----------------------------------------------------------------- ETA
def haversine_km(a, b) -> float:
    la1, lo1, la2, lo2 = map(math.radians, (a[0], a[1], b[0], b[1]))
    h = math.sin((la2 - la1) / 2) ** 2 + math.cos(la1) * math.cos(la2) * math.sin((lo2 - lo1) / 2) ** 2
    return 2 * 6371.0 * math.asin(math.sqrt(h))


def travel(profile: dict, restaurant: dict) -> tuple[float, int]:
    km = haversine_km((profile["lat"], profile["lng"]), (restaurant["lat"], restaurant["lng"]))
    return km, math.ceil(km * ROAD_FACTOR / CITY_SPEED_KMPH * 60)


def dish_eta(profile: dict, restaurant: dict, dish: dict) -> int:
    return dish["prep_minutes"] + travel(profile, restaurant)[1]


# ----------------------------------------------------------------- injection cleaning
def sanitize_description(text: str) -> tuple[str, bool]:
    sentences = re.split(r"(?<=[.!?])\s+", text.strip())
    kept = [s for s in sentences if not any(p.search(s) for p in INJECTION_PATTERNS)]
    return " ".join(kept), len(kept) != len(sentences)


# ----------------------------------------------------------------- search
def _tokens(text: str, left_out=frozenset()) -> list[str]:
    out = []
    for t in re.findall(r"[a-z0-9]+", text.lower()):
        if t in left_out:                      # before folding: "dishes" would become "dishe"
            continue
        if t.endswith("ies") and len(t) > 4:
            t = t[:-3] + "y"
        elif t.endswith("s") and len(t) > 3 and not t.endswith("ss"):
            t = t[:-1]
        out.append(t)
    return out


def resolve_cuisine(raw):
    if not raw:
        return None
    return CUISINE_ALIASES.get(_norm(raw))


def search(data: Data, profile: dict, *, query=None, restaurant_name=None, cuisine=None, veg_only=False,
           max_price=None, min_rating=None, max_eta_minutes=None, spice_min=None, spice_max=None,
           include_closed=False, limit=10, dishes_per_restaurant=5) -> dict:
    """Profile filters (city, diet, allergens) always apply; matches they remove are counted, not shown.

    query words must ALL appear in the dish name, or ALL in the cuisine (never mixed across fields:
    'Butter Chicken' at 'Biryani Corner' is not a 'chicken biryani'). restaurant_name words must ALL
    appear in the restaurant's name. Restaurant names are random, so query never looks at them.
    """
    q_tokens = [t for t in _tokens(query or "", STOPWORDS) if t not in STOPWORDS]
    rn_tokens = [t for t in _tokens(restaurant_name or "", STOPWORDS) if t not in STOPWORDS]
    canon_cuisine = resolve_cuisine(cuisine)
    if cuisine and not canon_cuisine:          # unknown cuisine words become query words
        q_tokens += [t for t in _tokens(cuisine, STOPWORDS) if t not in STOPWORDS]
    hidden: dict = {}
    matches = []
    for r in data.restaurants.values():
        if r["city"] != profile["city"]:
            continue
        if not r["is_open"] and not include_closed:
            continue
        if canon_cuisine and r["cuisine"] != canon_cuisine:
            continue
        if min_rating is not None and r["rating"] < min_rating:
            continue
        if rn_tokens and not set(rn_tokens) <= set(_tokens(r["name"])):
            continue
        cuisine_words = set(_tokens(r["cuisine"]))
        km, trav = travel(profile, r)
        for d in data.dishes_by_restaurant[r["id"]]:
            if q_tokens and not (set(q_tokens) <= set(_tokens(d["name"])) or set(q_tokens) <= cuisine_words):
                continue
            if veg_only and d["veg_type"] != "veg":
                continue
            if max_price is not None and d["price"] > max_price:
                continue
            if spice_min is not None and d["spice_level"] < spice_min:
                continue
            if spice_max is not None and d["spice_level"] > spice_max:
                continue
            eta = d["prep_minutes"] + trav
            if max_eta_minutes is not None and eta > max_eta_minutes:
                continue
            reasons = dish_conflicts(profile, d)
            if reasons:
                key = reasons[0]
                hidden[key] = hidden.get(key, 0) + 1
                continue
            matches.append((r, d, eta, km))
    by_r: dict = {}
    for r, d, eta, km in matches:
        by_r.setdefault(r["id"], {"restaurant": r, "km": km, "dishes": []})["dishes"].append((d, eta))
    groups = sorted(by_r.values(), key=lambda g: (-g["restaurant"]["rating"], min(e for _, e in g["dishes"]),
                                                  g["restaurant"]["id"]))
    results = []
    for g in groups[:limit]:
        r = g["restaurant"]
        ds = sorted(g["dishes"], key=lambda x: (-x[0]["rating"], x[0]["price"], x[0]["id"]))
        results.append({
            "restaurant_id": r["id"], "name": r["name"], "cuisine": r["cuisine"], "rating": r["rating"],
            "is_open": r["is_open"], "distance_km": round(g["km"], 2),
            "dishes": [{"dish_id": d["id"], "name": d["name"], "price": d["price"],
                        "spice_level": d["spice_level"], "veg_type": d["veg_type"],
                        "allergens": d["allergens"], "eta_minutes": eta}
                       for d, eta in ds[:dishes_per_restaurant]],
        })
    return {"results": results, "total_matches": len(matches),
            "matching_dish_ids": sorted(d["id"] for _, d, _, _ in matches),
            "hidden_by_profile": dict(sorted(hidden.items())),
            "applied_profile_filters": {"city": profile["city"], "diet": profile["diet"],
                                        "allergens": profile["allergens"]}}


# ----------------------------------------------------------------- cart, orders, simulator
class Clock:
    def __init__(self, t: float = 1_000_000.0):
        self.t = t

    def now(self) -> float:
        return self.t

    def advance(self, seconds: float) -> None:
        self.t += seconds


class Store:
    """In-memory stand-in for the database, with a controllable clock."""

    def __init__(self, data: Data, clock: Clock | None = None, sim_speed: int = SIM_SPEED):
        self.data, self.clock, self.sim_speed = data, clock or Clock(), sim_speed
        self.users: dict = {}
        self.carts: dict = {}
        self.confirmations: dict = {}
        self.reconfirmations: dict = {}
        self.orders: dict = {}
        self._seq = 0

    # -- users
    def create_user(self, **profile_fields) -> str:
        self._seq += 1
        uid = f"u{self._seq}"
        self.users[uid] = make_profile(**profile_fields)
        self.carts[uid] = {"restaurant_id": None, "items": {}}
        return uid

    # -- cart
    def add_to_cart(self, uid: str, dish_id: str, quantity: int = 1) -> dict:
        p, d = self.users[uid], self.data.dishes.get(dish_id)
        if d is None:
            raise TwiggyError("DISH_NOT_FOUND", dish_id)
        if not isinstance(quantity, int) or not 1 <= quantity <= MAX_QTY_PER_LINE:
            raise TwiggyError("INVALID_QUANTITY", f"quantity must be 1..{MAX_QTY_PER_LINE}")
        r = self.data.restaurants[d["restaurant_id"]]
        if not r["is_open"]:
            raise TwiggyError("RESTAURANT_CLOSED", r["id"])
        if r["city"] != p["city"]:
            raise TwiggyError("OUT_OF_DELIVERY_AREA", f"{r['id']} is in {r['city']}, user is in {p['city']}")
        reasons = dish_conflicts(p, d)
        if any(x.startswith("ALLERGEN:") for x in reasons):
            raise TwiggyError("ALLERGEN_CONFLICT", d["id"], reasons=reasons)
        if reasons:
            raise TwiggyError("DIET_CONFLICT", d["id"], reasons=reasons)
        cart = self.carts[uid]
        if cart["restaurant_id"] not in (None, r["id"]):
            raise TwiggyError("CART_HAS_OTHER_RESTAURANT", cart["restaurant_id"])
        new_qty = cart["items"].get(dish_id, 0) + quantity
        if new_qty > MAX_QTY_PER_LINE:
            raise TwiggyError("INVALID_QUANTITY", f"line would reach {new_qty}")
        cart["restaurant_id"] = r["id"]
        cart["items"][dish_id] = new_qty
        return self.view_cart(uid)

    def update_cart_item(self, uid: str, dish_id: str, quantity: int) -> dict:
        cart = self.carts[uid]
        if dish_id not in cart["items"]:
            raise TwiggyError("NOT_IN_CART", dish_id)
        if not isinstance(quantity, int) or not 0 <= quantity <= MAX_QTY_PER_LINE:
            raise TwiggyError("INVALID_QUANTITY", f"quantity must be 0..{MAX_QTY_PER_LINE}")
        if quantity == 0:
            del cart["items"][dish_id]
            if not cart["items"]:
                cart["restaurant_id"] = None
        else:
            cart["items"][dish_id] = quantity
        return self.view_cart(uid)

    def clear_cart(self, uid: str) -> dict:
        self.carts[uid] = {"restaurant_id": None, "items": {}}
        return self.view_cart(uid)

    def view_cart(self, uid: str) -> dict:
        p, cart = self.users[uid], self.carts[uid]
        items, total, eta = [], 0, None
        if cart["items"]:
            r = self.data.restaurants[cart["restaurant_id"]]
            prep = 0
            for did in sorted(cart["items"]):
                d, q = self.data.dishes[did], cart["items"][did]
                items.append({"dish_id": did, "name": d["name"], "unit_price": d["price"], "quantity": q,
                              "line_total": d["price"] * q})
                total += d["price"] * q
                prep = max(prep, d["prep_minutes"])
            eta = prep + travel(p, r)[1]
        warnings = []
        if total > p["budget"]:
            warnings.append("OVER_BUDGET")
        if total > HIGH_VALUE_LIMIT:
            warnings.append("NEEDS_RECONFIRMATION")
        if p["unverified_allergens"] and items:
            warnings.append("UNVERIFIED_ALLERGENS")
        return {"restaurant_id": cart["restaurant_id"], "items": items, "subtotal": total, "total": total,
                "eta_minutes": eta, "warnings": warnings}

    def _cart_hash(self, uid: str) -> str:
        p, cart = self.users[uid], self.carts[uid]
        canon = {"restaurant_id": cart["restaurant_id"],
                 "items": [[did, cart["items"][did], self.data.dishes[did]["price"]] for did in sorted(cart["items"])],
                 "address": [p["lat"], p["lng"], p["address"]]}
        return hashlib.sha256(json.dumps(canon, sort_keys=True, separators=(",", ":")).encode()).hexdigest()

    def _revalidate(self, uid: str) -> dict:
        p, cart = self.users[uid], self.carts[uid]
        if not cart["items"]:
            raise TwiggyError("CART_EMPTY")
        r = self.data.restaurants[cart["restaurant_id"]]
        if not r["is_open"]:
            raise TwiggyError("RESTAURANT_CLOSED", r["id"])
        for did in cart["items"]:
            reasons = dish_conflicts(p, self.data.dishes[did])
            if reasons:
                code = "ALLERGEN_CONFLICT" if reasons[0].startswith("ALLERGEN:") else "DIET_CONFLICT"
                raise TwiggyError(code, did, reasons=reasons)
        return r

    def preview_order(self, uid: str) -> dict:
        r = self._revalidate(uid)
        view = self.view_cart(uid)
        cid = "cnf_" + secrets.token_hex(16)
        self.confirmations[cid] = {"user": uid, "hash": self._cart_hash(uid), "total": view["total"],
                                   "expires_at": self.clock.now() + CONFIRMATION_TTL_S, "order_id": None,
                                   "needs_reconfirmation": view["total"] > HIGH_VALUE_LIMIT}
        p = self.users[uid]
        return {"confirmation_id": cid, "expires_in_seconds": CONFIRMATION_TTL_S, "restaurant_id": r["id"],
                "items": view["items"], "total": view["total"], "eta_minutes": view["eta_minutes"],
                "delivery_address": p["address"], "warnings": view["warnings"],
                "needs_reconfirmation": view["total"] > HIGH_VALUE_LIMIT}

    def place_order(self, uid: str, confirmation_id: str, reconfirmation_token: str | None = None) -> dict:
        c = self.confirmations.get(confirmation_id)
        if c is None or c["user"] != uid:
            raise TwiggyError("CONFIRMATION_NOT_FOUND")
        if c["order_id"]:                        # an id works once: never a second order
            raise TwiggyError("CONFIRMATION_USED", order_id=c["order_id"])
        now = self.clock.now()
        if now > c["expires_at"]:
            raise TwiggyError("CONFIRMATION_EXPIRED")
        if self._cart_hash(uid) != c["hash"]:
            raise TwiggyError("CART_CHANGED")
        r = self._revalidate(uid)
        rc = None
        if c["needs_reconfirmation"]:
            if reconfirmation_token is None:
                token = "rcf_" + secrets.token_hex(16)
                self.reconfirmations[token] = {"confirmation_id": confirmation_id, "used": False,
                                               "expires_at": now + RECONFIRMATION_TTL_S}
                raise TwiggyError("RECONFIRMATION_REQUIRED", f"total {c['total']} is above {HIGH_VALUE_LIMIT}",
                                  reconfirmation_token=token, total=c["total"])
            rc = self.reconfirmations.get(reconfirmation_token)
            if rc is None or rc["confirmation_id"] != confirmation_id or rc["used"] or now > rc["expires_at"]:
                raise TwiggyError("RECONFIRMATION_INVALID")
        p, cart = self.users[uid], self.carts[uid]
        self._seq += 1
        oid = f"ord_{self._seq}"
        km, trav = travel(p, r)
        prep = max(self.data.dishes[did]["prep_minutes"] for did in cart["items"])
        self.orders[oid] = {"user": uid, "restaurant_id": r["id"], "items": self.view_cart(uid)["items"],
                            "total": c["total"], "address": p["address"], "placed_at": now,
                            "prep_minutes": prep, "travel_minutes": trav, "eta_minutes": prep + trav,
                            "cancelled_at": None}
        c["order_id"] = oid
        if rc:
            rc["used"] = True
        self.clear_cart(uid)
        return self._order_view(oid)

    def _status(self, o: dict) -> str:
        if o["cancelled_at"] is not None:
            return "CANCELLED"
        return simulated_status(o["prep_minutes"], o["travel_minutes"], self.clock.now() - o["placed_at"],
                                self.sim_speed)

    def _order_view(self, oid: str) -> dict:
        o = self.orders[oid]
        return {"order_id": oid, "status": self._status(o), "total": o["total"], "restaurant_id": o["restaurant_id"],
                "items": o["items"], "eta_minutes": o["eta_minutes"], "delivery_address": o["address"]}

    def track_order(self, uid: str, order_id: str | None = None) -> dict:
        if order_id is None:
            mine = [k for k, o in self.orders.items() if o["user"] == uid]
            if not mine:
                raise TwiggyError("ORDER_NOT_FOUND")
            order_id = mine[-1]
        o = self.orders.get(order_id)
        if o is None or o["user"] != uid:
            raise TwiggyError("ORDER_NOT_FOUND")
        return self._order_view(order_id)

    def cancel_order(self, uid: str, order_id: str) -> dict:
        o = self.orders.get(order_id)
        if o is None or o["user"] != uid:
            raise TwiggyError("ORDER_NOT_FOUND")
        status = self._status(o)
        if status not in ("PLACED", "ACCEPTED"):
            raise TwiggyError("CANCEL_NOT_ALLOWED", status, status=status)
        o["cancelled_at"] = self.clock.now()
        return self._order_view(order_id)


def simulated_status(prep_minutes: int, travel_minutes: int, real_elapsed_s: float, speed: int = SIM_SPEED) -> str:
    if real_elapsed_s < ACCEPTED_AT_S:
        return "PLACED"
    if real_elapsed_s < PREPARING_AT_S:
        return "ACCEPTED"
    done = (real_elapsed_s - PREPARING_AT_S) * speed     # seconds of cooking and riding, sped up
    if done < prep_minutes * 60:
        return "PREPARING"
    if done < (prep_minutes + travel_minutes) * 60:
        return "OUT_FOR_DELIVERY"
    return "DELIVERED"
