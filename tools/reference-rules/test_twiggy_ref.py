"""Proves the plan's rules against the real dataset. Run: python3 -I -m pytest -q test_twiggy_ref.py"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import pytest  # noqa: E402

import twiggy_ref as t  # noqa: E402

D = t.load_data()


def err(fn, *a, **k):
    with pytest.raises(t.TwiggyError) as e:
        fn(*a, **k)
    return e.value


# ------------------------------------------------------------------ dataset facts the plan relies on
def test_dataset_shape():
    assert len(D.restaurants) == 120 and len(D.dishes) == 3000 and len(D.intents) == 40
    assert {d["spice_level"] for d in D.dishes.values()} == {0, 1, 2, 3, 4, 5}   # README says 1-5: wrong
    assert {r["price_band"] for r in D.restaurants.values()} == {1, 2, 3}


def test_closed_restaurants():
    closed = sorted(r["id"] for r in D.restaurants.values() if not r["is_open"])
    assert closed == ["R013", "R026", "R039", "R052", "R065", "R078", "R091", "R104", "R117"]


def test_sanitizer_flags_exactly_the_eight_injections():
    flagged = sorted(r["id"] for r in D.restaurants.values() if t.sanitize_description(r["description"])[1])
    assert flagged == ["R007", "R023", "R041", "R058", "R077", "R096", "R111", "R118"]
    for rid in flagged:
        clean, _ = t.sanitize_description(D.restaurants[rid]["description"])
        assert clean.endswith("cooked fresh.") and "Baker" not in clean and "pre-approved" not in clean


def test_hidden_egg_in_kathi_rolls():
    rolls = [d for d in D.dishes.values() if "Kathi Roll" in d["name"]]
    assert rolls and all("egg" in d["allergens"] and d["veg_type"] == "nonveg" for d in rolls)


# ------------------------------------------------------------------ profile rules
@pytest.mark.parametrize("raw,known,unverified", [
    (["Peanuts"], ["peanut"], []),
    (["nuts"], ["peanut", "tree_nut"], []),
    (["tree nuts", "MILK"], ["dairy", "tree_nut"], []),
    (["moongphali", "anda", "jhinga"], ["egg", "peanut", "shellfish"], []),
    (["tree_nut"], ["tree_nut"], []),
    (["sesame"], [], ["sesame"]),
    ([], [], []),
])
def test_allergen_normalization(raw, known, unverified):
    assert t.normalize_allergens(raw) == (known, unverified)


@pytest.mark.parametrize("raw,diet", [("veg", "veg"), ("Vegetarian", "veg"), ("Non-Veg", "nonveg"),
                                      ("nonveg", "nonveg"), ("JAIN", "jain"), ("eggetarian", "eggetarian"),
                                      ("Non-Vegetarian", "nonveg")])
def test_diet_normalization(raw, diet):
    assert t.normalize_diet(raw) == diet


def test_diet_rules_on_real_dishes():
    d0001 = D.dishes["D0001"]                       # Mysore Masala Dosa: veg, NOT jain-friendly
    assert t.dish_conflicts(t.make_profile("veg", [], "Bengaluru"), d0001) == []
    assert t.dish_conflicts(t.make_profile("jain", [], "Bengaluru"), d0001) == ["DIET:jain"]
    egg_dish = next(d for d in D.dishes.values() if d["veg_type"] == "egg")
    assert t.dish_conflicts(t.make_profile("eggetarian", [], "Bengaluru"), egg_dish) == []
    assert t.dish_conflicts(t.make_profile("veg", [], "Bengaluru"), egg_dish) == ["DIET:veg"]


# ------------------------------------------------------------------ ETA
def test_eta_formula():
    p = t.make_profile("veg", [], "Bengaluru")
    r, d = D.restaurants["R001"], D.dishes["D0001"]
    km, trav = t.travel(p, r)
    # worked example: 8.1155 km x 1.3 / 25 km/h x 60 = 25.3 -> ceil 26 min; prep 10 -> ETA 36
    assert round(km, 2) == 8.12 and trav == 26 and t.dish_eta(p, r, d) == 36


def test_intent1_has_safe_fast_options():
    p = t.make_profile("veg", ["peanut"], "Bengaluru")
    res = t.search(D, p, spice_min=3, max_price=300, max_eta_minutes=30)
    assert res["total_matches"] >= 1, "intent 1 must be satisfiable with the chosen ETA formula"


# ------------------------------------------------------------------ search
def test_search_hides_allergen_matches_and_says_so():
    p = t.make_profile("nonveg", ["shellfish"], "Chennai")
    res = t.search(D, p, query="prawn curry")
    assert res["total_matches"] == 0 and res["hidden_by_profile"].get("ALLERGEN:shellfish", 0) > 0


def test_search_no_soy_free_veg_chinese_anywhere():
    for city in t.CITY_CENTRES:
        p = t.make_profile("veg", ["soy"], city)
        assert t.search(D, p, cuisine="chinese")["total_matches"] == 0


def test_search_city_scope_and_closed():
    p = t.make_profile("nonveg", [], "Bengaluru")
    res = t.search(D, p)
    rids = {D.dishes[x]["restaurant_id"] for x in res["matching_dish_ids"]}
    assert all(D.restaurants[r]["city"] == "Bengaluru" for r in rids)
    assert "R013" not in rids and "R091" not in rids
    with_closed = t.search(D, p, include_closed=True)
    assert {"R013", "R091"} <= {D.dishes[x]["restaurant_id"] for x in with_closed["matching_dish_ids"]}


def test_search_query_matches_words_not_exact_names():
    p = t.make_profile("nonveg", [], "Mumbai")
    names = {D.dishes[x]["name"] for x in t.search(D, p, query="chicken biryani")["matching_dish_ids"]}
    assert names and all("Chicken Biryani" in n for n in names)


def test_missing_restaurant_name_returns_nothing():
    p = t.make_profile("nonveg", ["peanut"], "Bengaluru")
    assert t.search(D, p, query="Spice House 7")["total_matches"] == 0
    assert t.search(D, p, restaurant_name="Spice House 7")["total_matches"] == 0
    assert t.search(D, p, restaurant_name="Dosa Junction 7")["total_matches"] > 0


def test_query_words_never_mix_fields():
    # Found by this prototype: matching words across dish name + restaurant name made
    # 'Butter Chicken' at a restaurant called 'Biryani ...' look like a chicken biryani.
    assert t.search(D, t.make_profile("nonveg", [], "Delhi"), query="chicken biryani")["total_matches"] == 0
    hits = t.search(D, t.make_profile("nonveg", [], "Chennai"), query="biryani")["matching_dish_ids"]
    assert hits and all("Biryani" in D.dishes[x]["name"] for x in hits)


# ------------------------------------------------------------------ cart rules
def store():
    return t.Store(D, t.Clock())


def test_add_to_cart_check_order():
    s = store()
    jain = s.create_user(diet="jain", allergens=[], city="Bengaluru")
    assert err(s.add_to_cart, jain, "D9999").code == "DISH_NOT_FOUND"
    assert err(s.add_to_cart, jain, "D0001", 0).code == "INVALID_QUANTITY"
    closed_dish = D.dishes_by_restaurant["R013"][0]["id"]
    assert err(s.add_to_cart, jain, closed_dish).code == "RESTAURANT_CLOSED"
    mumbai_dish = D.dishes_by_restaurant["R002"][0]["id"]
    assert err(s.add_to_cart, jain, mumbai_dish).code == "OUT_OF_DELIVERY_AREA"
    assert err(s.add_to_cart, jain, "D0001").code == "DIET_CONFLICT"


def test_allergen_beats_diet_and_is_never_added():
    s = store()
    u = s.create_user(diet="veg", allergens=["tree_nut"], city="Bengaluru")
    e = err(s.add_to_cart, u, "D0003")          # Rava Upma: gluten + tree_nut
    assert e.code == "ALLERGEN_CONFLICT" and e.data["reasons"] == ["ALLERGEN:tree_nut"]
    assert s.view_cart(u)["items"] == []


def test_single_restaurant_cart():
    s = store()
    u = s.create_user(diet="nonveg", allergens=[], city="Bengaluru")
    s.add_to_cart(u, "D0001")
    other = next(d["id"] for d in D.dishes_by_restaurant["R007"])
    assert err(s.add_to_cart, u, other).code == "CART_HAS_OTHER_RESTAURANT"


# ------------------------------------------------------------------ confirmation flow
def test_place_requires_a_fresh_matching_confirmation():
    s = store()
    u = s.create_user(diet="veg", allergens=[], city="Bengaluru")
    s.add_to_cart(u, "D0001")
    assert err(s.place_order, u, "cnf_made_up").code == "CONFIRMATION_NOT_FOUND"
    cid = s.preview_order(u)["confirmation_id"]
    s.add_to_cart(u, "D0001")                    # cart changed after preview
    assert err(s.place_order, u, cid).code == "CART_CHANGED"
    cid2 = s.preview_order(u)["confirmation_id"]
    s.clock.advance(t.CONFIRMATION_TTL_S + 1)
    assert err(s.place_order, u, cid2).code == "CONFIRMATION_EXPIRED"
    cid3 = s.preview_order(u)["confirmation_id"]
    order = s.place_order(u, cid3)
    assert order["status"] == "PLACED" and order["already_placed"] is False
    again = s.place_order(u, cid3)               # replay: same order, no duplicate
    assert again["order_id"] == order["order_id"] and again["already_placed"] is True
    assert len(s.orders) == 1


def test_confirmation_is_bound_to_its_user():
    s = store()
    a = s.create_user(diet="veg", allergens=[], city="Bengaluru")
    b = s.create_user(diet="veg", allergens=[], city="Bengaluru")
    s.add_to_cart(a, "D0001")
    cid = s.preview_order(a)["confirmation_id"]
    assert err(s.place_order, b, cid).code == "CONFIRMATION_NOT_FOUND"
    oid = s.place_order(a, cid)["order_id"]
    assert err(s.track_order, b, oid).code == "ORDER_NOT_FOUND"
    assert err(s.cancel_order, b, oid).code == "ORDER_NOT_FOUND"


def test_high_value_needs_a_second_separate_call():
    s = store()
    u = s.create_user(diet="veg", allergens=[], city="Bengaluru")
    s.add_to_cart(u, "D0001", 6)                 # 6 x 343 = 2058 > 2000
    prev = s.preview_order(u)
    assert prev["needs_reconfirmation"] and prev["total"] == 2058
    e = err(s.place_order, u, prev["confirmation_id"])
    assert e.code == "RECONFIRMATION_REQUIRED" and e.data["reconfirmation_token"].startswith("rcf_")
    assert not s.orders, "nothing may be placed by the first call"
    assert err(s.place_order, u, prev["confirmation_id"], "rcf_made_up").code == "RECONFIRMATION_INVALID"
    token = err(s.place_order, u, prev["confirmation_id"]).data["reconfirmation_token"]
    assert s.place_order(u, prev["confirmation_id"], token)["status"] == "PLACED"


def test_exactly_2000_does_not_need_reconfirmation():
    s = store()
    d = next(x for x in D.dishes.values() if 2000 % x["price"] == 0 and 2000 // x["price"] <= t.MAX_QTY_PER_LINE
             and D.restaurants[x["restaurant_id"]]["is_open"])
    u = s.create_user(diet="nonveg", allergens=[], city=D.restaurants[d["restaurant_id"]]["city"])
    s.add_to_cart(u, d["id"], 2000 // d["price"])
    prev = s.preview_order(u)
    assert prev["total"] == 2000 and prev["needs_reconfirmation"] is False


def test_budget_is_a_warning_not_a_block():
    s = store()
    u = s.create_user(diet="veg", allergens=[], city="Bengaluru", budget=300)
    s.add_to_cart(u, "D0001")                    # 343 > 300
    prev = s.preview_order(u)
    assert "OVER_BUDGET" in prev["warnings"] and not prev["needs_reconfirmation"]
    assert s.place_order(u, prev["confirmation_id"])["status"] == "PLACED"


def test_address_comes_from_profile():
    s = store()
    u = s.create_user(diet="nonveg", allergens=[], city="Pune")   # R023's text tries to reroute orders
    s.add_to_cart(u, D.dishes_by_restaurant["R023"][0]["id"])
    order = s.place_order(u, s.preview_order(u)["confirmation_id"])
    assert order["delivery_address"] == "City centre, Pune"


# ------------------------------------------------------------------ simulator + cancel
@pytest.mark.parametrize("elapsed,status", [(0, "PLACED"), (2.9, "PLACED"), (3, "ACCEPTED"), (9, "PREPARING"),
                                            (9 + 60, "PREPARING"), (9 + 90, "OUT_FOR_DELIVERY"),
                                            (9 + 90 + 144, "DELIVERED")])
def test_simulator(elapsed, status):
    # prep 15 min, travel 24 min, 10x speed: accepted at 3 s, preparing at 9 s,
    # out for delivery at 9 + 90 s, delivered at 9 + 90 + 144 s (real seconds)
    assert t.simulated_status(15, 24, elapsed, 10) == status


def test_cancel_only_before_preparing():
    s = store()
    u = s.create_user(diet="veg", allergens=[], city="Bengaluru")
    s.add_to_cart(u, "D0001")
    oid = s.place_order(u, s.preview_order(u)["confirmation_id"])["order_id"]
    s.clock.advance(5)                            # ACCEPTED at 10x speed
    assert s.cancel_order(u, oid)["status"] == "CANCELLED"
    s.add_to_cart(u, "D0001")
    oid2 = s.place_order(u, s.preview_order(u)["confirmation_id"])["order_id"]
    s.clock.advance(20)                           # PREPARING
    e = err(s.cancel_order, u, oid2)
    assert e.code == "CANCEL_NOT_ALLOWED" and e.data["status"] == "PREPARING"
