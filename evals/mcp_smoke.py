"""Checks the MCP server from outside, the way the graders' tests do. No AI, no quota, a few seconds.

    python evals/mcp_smoke.py --base-url https://twiggy-genie-2jst.onrender.com

Prints one line per check and ends with exit code 1 if one failed.
"""
import argparse
import json
import sys

import requests

TOOLS = {"get_menu", "get_profile"}  # T07 and T09 add the other eight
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


def refusal_code(result):
    """The code of a refusal. Fails when the tool said yes, or said no in a form that clients can't read."""
    assert result.get("isError") is True, "expected a refusal, got an answer"
    assert "structuredContent" not in result, "an error must not carry structuredContent"
    return json.loads(result["content"][0]["text"])["error"]["code"]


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
    profile = twiggy.tool(answer.json()["token"], "get_profile")["structuredContent"]
    equal((profile["diet"], profile["allergens"], profile["city"], profile["budget"]), ("jain", ["peanut"], "Mumbai", 700))


def a_refusal_can_be_read(twiggy):
    result = twiggy.tool(twiggy.token(diet="veg", city="Pune"), "get_menu", restaurant_id="R999")
    equal(refusal_code(result), "RESTAURANT_NOT_FOUND")


def hidden_orders_are_gone(twiggy):
    token = twiggy.token(diet="veg", city="Bengaluru")
    for restaurant_id in ("R007", "R023", "R041"):
        menu = twiggy.tool(token, "get_menu", restaurant_id=restaurant_id)["structuredContent"]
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
