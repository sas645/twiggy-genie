# Reference rules (Python prototype)

Not part of the product. Before writing any Java, every rule in `docs/DOMAIN_RULES.md` was implemented here in
plain Python and tested against the real dataset, so the plan was proven before the build started.

- `twiggy_ref.py`: the rules (profile, dish safety, ETA, search, description cleaning, cart, confirmations,
  the ₹2,000 two-step, simulator)
- `test_twiggy_ref.py`: 44 tests on the real data (run: `python -m pytest -q`, needs `pip install pytest`)
- `export_golden.py`: writes `testdata/golden/*.json`; each order scenario is checked against the prototype
  before it's exported (run: `python export_golden.py ../../testdata/golden`)

It also caught a real bug before any Java existed: matching query words across the dish name and the restaurant
name made "Butter Chicken" at a restaurant called "Biryani …" look like a chicken biryani in Delhi. The rule was
fixed and `test_query_words_never_mix_fields` guards it.

If you change a rule: change it here first, rerun the tests, re-export the golden files, then update the Java code.
