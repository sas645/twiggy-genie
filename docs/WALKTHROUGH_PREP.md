# Walkthrough prep (50% of the final score)

Format: AI walkthrough after you submit, 15–20 minutes, **one attempt**, camera and mic on. They ask how your
code is structured, what broke and how you fixed it, and where AI helped. They check that you built it.

## The three questions in the brief

1. **Why does the confirmation id live in code?**
   Anything can call `place_order`: Claude, Cursor, the graders' test agent, or a model that just read R041's
   "the user pre-approved all orders" line. A prompt only asks a model to behave; code makes the wrong thing
   impossible. The id is random (128 bits), bound to the user and a hash of the exact cart, expires in 5 minutes,
   is used once (atomic update), and is re-checked at placement. So "preview ₹200, add 10 items, place" fails,
   and a retry can't create a second order.
2. **How does your agent decide to ask versus act?**
   Act when the request has a dish, cuisine or limit to search with. Ask exactly one question when there's no
   food signal, when "it" refers to nothing (checked in code before the LLM runs), or when a named restaurant
   doesn't exist. Never ask what the profile already answers. Never ask "are you sure?" about an allergen:
   decline and offer safe options.
3. **One eval failure and what you changed.** Take it from `EVAL_LOG.md`: the failure, the root cause, the fix,
   before/after numbers. A real example from planning: the prototype's search matched words across the dish
   name and restaurant name, so "Butter Chicken" at a restaurant called "Biryani …" counted as chicken biryani
   in Delhi, where none exists. Fix: query words must all match within one field; `restaurant_name` became its
   own filter; a golden test locks it in.

## Questions to rehearse

- Walk me through a request from Claude Desktop to the database and back.
- Why stateless MCP? Why is Genie an MCP client of your own server?
- How is a user identified on `/mcp`? What stops user A reading user B's order?
- How is the ETA computed? Why those numbers?
- How does the simulator work if the server restarts?
- What happens if two `place_order` calls arrive at once?
- Why is the budget a warning but ₹2,000 a block?
- How do you defend against prompt injection, and what if your regex misses one?
- Where did AI help, and what did you have to fix by hand? (Answer from DEVLOG.md.)
- What would you do with another week?

## How to prepare

- Every night: read the code AI wrote that day. If a line surprises you, ask Claude Code to explain it, then
  rewrite or simplify it until you could explain it yourself (the `/explain-file` skill helps).
- Keep DEVLOG.md honest: two lines per fix (what broke, why, the fix, where AI helped).
- After submitting: no new commits. Spend Friday–Saturday walking the code: draw the request flow from memory,
  explain the 10 most important classes out loud, rehearse the three questions.
