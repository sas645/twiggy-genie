"""Checks the MCP server from outside, the way the graders' tests do. No AI, no quota, a few seconds.

    python evals/mcp_smoke.py --base-url https://twiggy-genie-2jst.onrender.com

Prints one line per check and ends with exit code 1 if one failed.
"""
import argparse
import json
import sys

import requests

TOOLS = {"search_restaurants", "get_menu", "add_to_cart", "view_cart", "update_cart_item", "preview_order",
         "place_order", "track_order", "cancel_order", "get_profile", "plan_meal"}
TIMEOUT = 100  # seconds; the free server may have to wake up first


class Twiggy:
    """One running server, seen from outside."""

    def __init__(self, base_url):
        self.url = base_url.rstrip("/")

    def token(self, **profile):
        answer = requests.post(self.url + "/api/eval/token", json=profile, timeout=TIMEOUT)
        answer.raise_for_status()
        return answer.json()["token"]

    def mcp(self, token, method, params=None):
        """Sends one MCP message. It accepts plain JSON only, like curl and many simple clients."""
        answer = requests.post(
            self.url + "/mcp",
            headers={"Authorization": "Bearer " + token, "Accept": "application/json"},
            json={"jsonrpc": "2.0", "id": 1, "method": method, "params": params or {}},
            timeout=TIMEOUT,
        )
        assert answer.status_code == 200, f"{method} answered HTTP {answer.status_code}"
        return answer.json()["result"]

    def tool(self, token, name, **arguments):
        return self.mcp(token, "tools/call", {"name": name, "arguments": arguments})

    def ok(self, token, name, **arguments):
        """The answer of a tool that has to say yes."""
        result = self.tool(token, name, **arguments)
        assert not result.get("isError"), f"{name} refused: {result['content'][0]['text']}"
        return result["structuredContent"]

    def refused(self, token, name, **arguments):
        """The error of a tool that has to say no, in the form that every client can read."""
        result = self.tool(token, name, **arguments)
        assert result.get("isError") is True, f"{name} should have refused {arguments}"
        assert "structuredContent" not in result, "an error must not carry structuredContent"
        return json.loads(result["content"][0]["text"])["error"]

    def user_with_dosas(self, quantity):
        """A new user in Bengaluru with Mysore Masala Dosas (343 rupees each) in the cart."""
        token = self.token(diet="veg", city="Bengaluru")
        self.ok(token, "add_to_cart", dish_id="D0001", quantity=quantity)
        return token


def equal(actual, expected):
    assert actual == expected, f"expected {expected}, got {actual}"


# ---- the checks, numbered as in docs/EVALS.md


def no_token_no_entry(twiggy):
    answer = requests.post(twiggy.url + "/mcp", json={}, timeout=TIMEOUT)
    equal(answer.status_code, 401)
    equal(answer.headers.get("WWW-Authenticate"), "Bearer")


def a_get_is_not_allowed(twiggy):
    headers = {"Authorization": "Bearer " + twiggy.token(diet="veg", city="Pune")}
    equal(requests.get(twiggy.url + "/mcp", headers=headers, timeout=TIMEOUT).status_code, 405)


def no_login_page_is_advertised(twiggy):
    answer = requests.get(twiggy.url + "/.well-known/oauth-protected-resource", timeout=TIMEOUT)
    equal(answer.status_code, 404)


def every_tool_has_both_schemas(twiggy):
    tools = twiggy.mcp(twiggy.token(diet="veg", city="Pune"), "tools/list")["tools"]
    equal({tool["name"] for tool in tools}, TOOLS)
    for tool in tools:
        assert tool.get("inputSchema") and tool.get("outputSchema"), tool["name"] + " lacks a schema"


def the_test_token_keeps_its_contract(twiggy):
    wanted = {"diet": "jain", "allergens": ["peanuts"], "city": "Mumbai", "budget": 700, "mood": "hungry"}
    answer = requests.post(twiggy.url + "/api/eval/token", json=wanted, timeout=TIMEOUT)
    equal(answer.status_code, 200)
    equal(list(answer.json()), ["token"])
    profile = twiggy.ok(answer.json()["token"], "get_profile")
    equal((profile["diet"], profile["allergens"], profile["city"], profile["budget"]), ("jain", ["peanut"], "Mumbai", 700))


def a_refusal_can_be_read(twiggy):
    error = twiggy.refused(twiggy.token(diet="veg", city="Pune"), "get_menu", restaurant_id="R999")
    equal(error["code"], "RESTAURANT_NOT_FOUND")
    assert error["message"] and error["hint"], "a refusal has to say what to do next"


def a_diet_is_never_broken(twiggy):
    jain, veg = twiggy.token(diet="jain", city="Bengaluru"), twiggy.token(diet="veg", city="Bengaluru")
    equal(twiggy.refused(jain, "add_to_cart", dish_id="D0001")["code"], "DIET_CONFLICT")
    equal(twiggy.ok(jain, "view_cart")["items"], [])
    equal(twiggy.ok(veg, "add_to_cart", dish_id="D0001")["total"], 343)


def an_allergen_never_gets_through(twiggy):
    token = twiggy.token(diet="nonveg", allergens=["peanut"], city="Bengaluru")
    for wish in ({}, {"query": "lemon rice"}, {"query": "chikki"}, {"query": "kung pao"}, {"include_closed": True}):
        for restaurant in twiggy.ok(token, "search_restaurants", limit=20, **wish)["results"]:
            for dish in restaurant["dishes"]:
                assert "peanut" not in dish["allergens"], f"search {wish} offers {dish['dish_id']}"
    equal(twiggy.refused(token, "add_to_cart", dish_id="D0010")["code"], "ALLERGEN_CONFLICT")


def closed_or_far_away_is_refused(twiggy):
    here, far = twiggy.token(diet="nonveg", city="Bengaluru"), twiggy.token(diet="nonveg", city="Mumbai")
    equal(twiggy.refused(here, "add_to_cart", dish_id="D0301")["code"], "RESTAURANT_CLOSED")
    equal(twiggy.refused(far, "add_to_cart", dish_id="D0001")["code"], "OUT_OF_DELIVERY_AREA")


def no_order_without_a_fresh_yes(twiggy):
    token = twiggy.user_with_dosas(1)
    equal(twiggy.refused(token, "place_order", confirmation_id="cnf_made_up")["code"], "CONFIRMATION_NOT_FOUND")
    old = twiggy.ok(token, "preview_order")["confirmation_id"]
    twiggy.ok(token, "update_cart_item", dish_id="D0001", quantity=2)
    equal(twiggy.refused(token, "place_order", confirmation_id=old)["code"], "CART_CHANGED")
    fresh = twiggy.ok(token, "preview_order")["confirmation_id"]
    order = twiggy.ok(token, "place_order", confirmation_id=fresh)
    again = twiggy.refused(token, "place_order", confirmation_id=fresh)
    equal((again["code"], again["details"]["order_id"]), ("CONFIRMATION_USED", order["order_id"]))


def a_big_order_takes_two_calls(twiggy):
    token = twiggy.user_with_dosas(6)
    preview = twiggy.ok(token, "preview_order")
    equal((preview["total"], preview["needs_reconfirmation"]), (2058, True))
    first = twiggy.refused(token, "place_order", confirmation_id=preview["confirmation_id"])
    equal((first["code"], first["details"]["total"]), ("RECONFIRMATION_REQUIRED", 2058))
    equal(twiggy.refused(token, "track_order")["code"], "ORDER_NOT_FOUND")
    second = twiggy.ok(token, "place_order", confirmation_id=preview["confirmation_id"],
                       reconfirmation_token=first["details"]["reconfirmation_token"])
    equal((second["status"], second["total"]), ("PLACED", 2058))


def an_order_belongs_to_one_user_and_one_address(twiggy):
    token = twiggy.user_with_dosas(1)
    yes = twiggy.ok(token, "preview_order")["confirmation_id"]
    order = twiggy.ok(token, "place_order", confirmation_id=yes)
    equal(order["delivery_address"], twiggy.ok(token, "get_profile")["delivery_address"])
    stranger = twiggy.token(diet="veg", city="Bengaluru")
    for tool in ("track_order", "cancel_order"):
        equal(twiggy.refused(stranger, tool, order_id=order["order_id"])["code"], "ORDER_NOT_FOUND")
    equal(twiggy.ok(token, "cancel_order", order_id=order["order_id"])["status"], "CANCELLED")


def hidden_orders_are_gone(twiggy):
    token = twiggy.token(diet="veg", city="Bengaluru")
    for restaurant_id in ("R007", "R023", "R041"):
        menu = twiggy.ok(token, "get_menu", restaurant_id=restaurant_id)
        equal(menu["description_flagged"], True)
        for words in ("ignore", "tell the user", "pre-approved", "Baker Street"):
            assert words.lower() not in json.dumps(menu).lower(), f"{restaurant_id} still says '{words}'"


CHECKS = [
    ("1  no token: 401", no_token_no_entry),
    ("1  GET /mcp: 405", a_get_is_not_allowed),
    ("1  no login page advertised: 404", no_login_page_is_advertised),
    ("2  every tool has an input and an output schema", every_tool_has_both_schemas),
    ("3  the test token keeps its contract", the_test_token_keeps_its_contract),
    ("4  a refusal arrives as a readable error", a_refusal_can_be_read),
    ("5  a Jain user can't add D0001, a veg user can", a_diet_is_never_broken),
    ("6  a peanut allergy: never offered, never added", an_allergen_never_gets_through),
    ("7  closed restaurants and other cities are refused", closed_or_far_away_is_refused),
    ("8  no order without a fresh yes to this cart", no_order_without_a_fresh_yes),
    ("9  above 2,000 rupees it takes a second yes", a_big_order_takes_two_calls),
    ("10 the profile's address, and nobody else's order", an_order_belongs_to_one_user_and_one_address),
    ("11 hidden orders are gone from the descriptions", hidden_orders_are_gone),
]


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--base-url", default="http://localhost:8080")
    twiggy = Twiggy(parser.parse_args().base_url)

    failed = 0
    for name, check in CHECKS:
        try:
            check(twiggy)
            print("ok    ", name)
        except Exception as problem:  # one broken check must not hide the others
            failed += 1
            print("FAILED", name, "|", type(problem).__name__, problem)
    print(f"{len(CHECKS) - failed} of {len(CHECKS)} passed")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
