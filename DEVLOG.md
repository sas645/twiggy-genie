# Dev log

One entry per task or fix. The walkthrough asks what broke, how you fixed it, and where AI helped: answer it
here as you go.

## Template

```markdown
### YYYY-MM-DD HH:MM · T0X <task name>
- **Changed:** <files / classes, one line each>
- **Broke:** <what went wrong, or "nothing">
- **Fixed by:** <the fix and why it works>
- **AI helped with:** <what Claude Code wrote or suggested; what you changed by hand>
- **Without AI:** <what you wrote, decided or checked yourself>
- **Commit:** <hash>
```

---

### 2026-12-21 · Planning (before any code)
- **Changed:** plan, domain rules, golden test files, CLAUDE.md
- **Broke:** the prototype's search matched words across the dish name and restaurant name, so "Butter Chicken"
  at a restaurant called "Biryani …" counted as chicken biryani in Delhi, where none exists.
- **Fixed by:** query words must all match within the dish name or within the cuisine; `restaurant_name` is a
  separate filter; `search.json` locks it in.
- **AI helped with:** Claude analysed the dataset, wrote the Python rules prototype and generated the golden files.

### 2026-12-22 · Plan review (before any app code)
- **Changed:** the screens (your cart as a steel plate), 10 MCP tools instead of 12, three free Gemini models instead of
  a second provider, a cancel window in the order simulator, and a schedule with commits on all five days.
- **Broke:** in a throwaway test app, held to a tenth of a processor core, the start took 121 s. When a Gemini model was
  busy, Google's library kept retrying it for 15–18 s. A refusal from an MCP tool arrived twice in one answer.
- **Fixed by:** a class cache recorded while the Docker image is built (60 s); a Gemini client that tries once, so the
  next model can answer; refusals thrown with an empty cause, because the MCP library adds the cause's message to the text.
- **AI helped with:** Claude reviewed the plan against the brief, built the test app and drew the screens. A second Claude
  chat reviewed the plan again and noticed that it had commits on only three of the five days.
- **Without AI:** I turned down two screen designs because they looked generic.
- **Commit:** 58d713e and the one after it

### 2026-12-22 23:22 · T00 Skeleton and live URL
- **Changed:** `HealthController` answers whether the app is awake. `ReactPages` sends the React page for addresses such as
  `/login`, and leaves `/api`, `/mcp` and `/.well-known` to answer a real 404. `WebRoutesTest` checks both (8 tests). Plus
  the React start page and the `Dockerfile`. Live on Render's free plan in Singapore.
- **Broke:** in a local run without a React build, `/` answered 500.
- **Fixed by:** one more condition in `ReactPages`: if there's no built page to send, the answer is 404.
- **Measured:** Java starts in 15 s on Render (0.1 CPU, class cache on). The first deploy took 2 minutes.
- **AI helped with:** Claude wrote the code and the tests from `docs/TASKS.md` and filled in Render's form.
- **Without AI:** I created the GitHub repo and the Render account, and pushed.
- **Commit:** b960004

### 2026-12-23 20:10 · T01 to T05 Database, sign-in, first MCP tools, safety check, search
- **Changed:** `V1__init.sql` creates all tables and `CatalogLoader` fills them once. `AccountService` and `TokenService` do
  sign-up, login and tokens. `ToolRunner` runs every MCP tool with the user from the token. `DishSafety` checks diet and
  allergens. `CatalogService` does search and menus. `evals/mcp_smoke.py` checks the server from outside.
- **Broke:** broken JSON sent to `/mcp` came back with a Java stack trace. Changing only the city in a profile deleted the
  allergens. A search for "paneer dishes" found nothing. Logout didn't end a bearer key.
- **Fixed by:** a Jackson mixin that lets only the error out; missing profile fields stay as they were; filler words are
  removed before the plural is cut off (in the Python prototype too); logout reads the header as well.
- **Still open:** `Eta` (the travel time) isn't written yet, so search and menus don't work. Nothing of this is deployed.
- **AI helped with:** Claude wrote this code and its tests, and found the four bugs by trying the app and reviewing the code.

### 2026-12-24 23:07 · T06 to T09 Cart, orders, all MCP tools
- **Changed:** `CartService` runs every check before a dish lands in the cart. `OrderService` does preview, place, track and
  cancel. `DeliverySimulator` works out an order's status from the time that has passed. `CartTools`, `OrderTools` and
  `CatalogTools` offer it all over MCP, and `ToolLog` writes one row per call. `mcp_smoke.py` has all 11 checks.
- **Broke:** nothing in the tests except one that expected a wrong restaurant name. The review found a gap: if the address in
  the profile changes after the preview, the old confirmation still works and the order goes to the new address.
- **Fixed by:** the confirmation compares the address text as well, so a new address needs a new yes (`CART_CHANGED`). The rule
  used to compare only the city's coordinates; I decided to change it.
- **Checked:** with a stand-in for `Eta`, all 644 tests and all 13 smoke script lines pass. Claude removed eight safety rules on
  purpose in a copy, and a test noticed each one.
- **Still open:** `Eta`. Without it, 55 tests fail and everything with a delivery time answers with an error. Not deployed yet.
- **AI helped with:** Claude wrote this code, its tests and the smoke checks, and reviewed them.

### 2026-12-25 23:50 · T10 to T13 Genie, the pages, the eval script
- **Changed:** `POST /api/chat` streams Genie's answer. `Genie` runs one turn: buttons and a plain yes are code, the rest goes to
  Gemini. `GenieTools` is an MCP client of our own `/mcp` and hides `place_order` from the model. `SaidLimits` reads "under 300"
  and "no peanuts". The login, chat and profile pages are there, with the cart as a steel plate. `evals/run_evals.py` runs the
  sample intents, and `GET /api/eval/report` shows what really happened to a test user.
- **Broke:** reviewing the finished chat turned up two mistakes. Someone who said "I'm vegetarian" after the order card was shown
  could still order the chicken in the cart with that card. And when the AI was busy, limits typed in that message were
  forgotten. Also, browsers loaded all pictures again on every visit.
  And with a total above the typed "under 300", the button "Check the order" only repeated the question.
- **Fixed by:** code checks the cart against the typed limits once more before it places an order; what was said is saved
  before the AI is asked; browsers may keep the pictures and only ask whether they changed;
  that button is now an action of its own (`review`) that means "keep it, show me the card".
- **Checked:** all 700 tests pass with a stand-in for `Eta`; without it 71 fail. In a browser, with a stand-in for Gemini: sign up, search, add,
  "make it two", a refused peanut dish, the second yes above ₹2,000, cancel, and the phone layout. The eval script runs all 40
  intents against the stand-in and notices runs that were broken on purpose.
- **Still open:** `Eta`, the real Gemini, a run on the live link, a real MCP client app. So there are no eval numbers yet.
- **AI helped with:** Claude wrote all of this, tested it and found the mistakes. I asked for the remaining tasks in one go.

### 2026-12-26 00:35 · T04 Travel time
- **Changed:** `Eta` works out the distance to a restaurant (haversine formula) and the minutes on the road: 30% more than the
  straight line, at 25 km/h, rounded up. Search, menus, carts and orders need it, so they work now.
- **Broke:** nothing. All 3,000 golden cases were right the first time.
- **Checked:** all 700 tests and all 13 smoke checks pass in the real project. The Docker file's steps for the jar and the class
  cache work outside Docker. With Render's memory settings, 120 chats three at a time used 405 MB at most.
- **Checked on Neon (00:42):** the app created its tables and loaded the restaurants on the real database, and all 13 smoke
  checks pass there. This ran on my computer, not on Render.
- **Still open:** the real Gemini, the deploy and the eval numbers.
- **AI helped with:** Claude wrote it. I had planned to write this class myself, but asked Claude for it to save time.

### 2026-12-26 01:20 · T13 First run on the live link
- **Changed:** the app is live with Neon and the real Gemini. After the first eval run, Genie's prompt got three clearer rules:
  choose when the user leaves it to you, search only for dish names, answer in the language of the message.
- **Broke:** 10 of 25 eval requests. Genie kept asking instead of choosing. "Something spicy under ₹300" found 0 dishes, because
  it looked for dishes with "spicy" in the name, and an English question got a Hinglish answer.
- **Checked:** all 13 smoke checks on the live link, 25 eval requests (0 broken rules), and the first page and the chat as a guest.
- **Still open:** a second eval run after the deploy, a full order on the live page, a real MCP client app.
- **AI helped with:** Claude ran the checks, found the causes in the recorded chats and changed the prompt.

### 2026-12-26 01:45 · T10 and T11 The chat when things don't go straight
- **Changed:** I tried the live page and asked for this. Pages: no needless scrolling, the plate is always visible on a phone, the
  chat stays when you open another page. Chat: undo, go back, "my usual", more dishes of the same kitchen, a choice when a dish
  is from a second restaurant, the nearest match when nothing fits, a meal for a group (`plan_meal`), speaking instead of typing.
- **Broke:** the start page was up to 481 px too tall. On a phone the plate only showed once the cart had food. Opening "Your plate" deleted the whole
  chat, because the chat page kept it and React throws a page away when you leave it. While building: "allergic to
  mustard, show me a curry" was first read as a second allergy to "me a".
- **Fixed by:** `App` keeps the chat now (`useChat`), and the browser tab saves it for a reload. The sentence is cut at words like
  "show".
- **Changed tests:** without AI quota Genie now searches by herself, so one test that expected "Genie is busy" expects that search;
  a new test keeps the busy answer for messages without food. Two tests list the new tool.
- **Checked:** all 788 tests pass. In a browser, with a stand-in for Gemini: all of the above on a desktop and a phone size.
- **Still open:** the same on the live link with the real Gemini, and the second eval run.
- **AI helped with:** Claude found the causes, wrote the code and the tests. I found the page mistakes and asked for the rest.

### 2026-12-26 21:30 · T13 and T14 Second run on the live link
- **Changed:** the password field got an eye button to show what you typed. The README has the new numbers and no empty spots.
- **Broke:** the smoke script failed one check on the live link: it still expected ten tools, and there are eleven now.
- **Fixed by:** the script knows `plan_meal`.
- **Checked on the live link:** 25 of 25 eval requests, 13 of 13 smoke checks, and one whole chat: a dinner for four, undo, an order, its
  status, cancelling it, and "my usual" in a new chat.
- **Still open:** the voice button with a real voice, a real MCP client app.
- **AI helped with:** Claude made the changes and ran the checks. I asked for the eye button.

### 2026-12-26 21:45 · T11 Chat history
- **Changed:** "History" lists a person's earlier chats. A click opens one, and they can go on from there. The chats were already in the
  database, so there is no new table: two addresses that only read, and one page.
- **Broke:** with a fourth link the menu was up to 35 px too wide on small phones, and "Log out" was cut off. And old chats made a new
  mistake possible: "undo" in an old chat would have brought back an outdated cart.
- **Fixed by:** smaller gaps on phones; a cart change in one chat clears "undo" in the person's other chats.
- **Checked:** all 794 tests pass, six of them new: nobody can read someone else's chat, and a yes in an old chat never orders an
  outdated cart. In a browser on my computer: desktop and phone sizes.
- **Still open:** the same on the live link.
- **AI helped with:** Claude wrote it. The idea was mine.

### 2026-12-26 21:50 · T11 Welcome back
- **Changed:** the start page looks up what belongs to this person: the last order with "Order again", or the chat they left. "History" also
  lists every order with its dishes, price, address and status, and each one can be ordered again. Orders now carry their time
  (`placed_at`).
- **Broke:** right after ordering, the time had more digits than later from the database, so one order looked different twice. A test that
  compares both noticed it. The pictures in the order list covered the text.
- **Fixed by:** the time is cut to whole seconds; the pictures have a fixed size.
- **Checked:** all 795 tests pass. In a browser on my computer with two accounts: each sees only their own orders, and logging in again
  brings them back.
- **Still open:** the same on the live link.
- **AI helped with:** Claude wrote it. I asked for it, because a list of old chats alone didn't help someone who has ordered before.

### 2026-12-26 21:59 · T11 Orders and their chats
- **Changed:** the database now knows which chat led to which order (`chat_messages.order_id`, migration V3). "History" shows an order with
  its details, "Order again" and "See the chat" on one card. Chats without an order have their own list, and the one used last stands on top
  as "Continue from where you left off".
- **Checked:** all 797 tests pass: a chat with two orders, an order above ₹2,000 that counts only after the second yes. In a browser on my
  computer also an order without a chat, as another AI app would place it.
- **Still open:** orders from before this change have no link to their chat. The same on the live link.
- **AI helped with:** Claude wrote it. How orders and chats belong together was my decision.

### 2026-12-26 22:33 · T13 Group orders and Hinglish
- **Changed:** "Order with friends" under the cart makes a link. Friends open it, as guests too, and put their dishes on the same plate;
  everyone sees who wants what. Two new tables (V4). 12 Hinglish requests for the eval script.
- **Why it is safe:** a friend's dish goes through the same `CartService.add`. It must fit the friend's rules and the host's. Only the host
  orders, and a dish that comes after the preview needs a new yes.
- **What broke:** "undo" in the host's chat would have thrown a friend's dish away, so a friend's change now clears the undo. The cart card
  got too tall for small screens. The Hinglish run showed that "mungfali se allergy" wasn't read as a peanut allergy; fixed.
- **Checked:** all 821 tests pass, and two people in a browser on my computer. Hinglish on the live link: 11 of 12.
- **Still open:** group orders on the live link. One Hinglish request was answered in English.
- **AI helped with:** Claude wrote the code, the tests and the Hinglish requests. I asked for both features.

### 2026-12-26 22:38 · T14 Second look at the new code
- **What broke:** a friend's dish that came while Genie was still answering was lost after "undo". "doodh aur mungfali se allergy" was read
  as one allergy, not two. The page asked for the cart in the middle of an answer, and the order card could vanish.
- **Fixed:** all three. For the first two I had tests that failed before the fix and pass now.
- **Checked:** all 827 tests pass, and one group order from the first dish to the history page in a browser on my computer.
- **AI helped with:** Claude found the mistakes in its own code when I asked if all bugs were gone, and fixed them.

### 2026-12-26 22:56 · T14 Genie's language
- **Built:** a choice between English and Hinglish on "My plate". It is saved with the account, English is the default. Genie's own
  sentences stand in the code in both languages side by side, and the AI is told which one to use.
- **Why with the account and not with the food rules:** `get_profile` for other AI apps stays exactly as it was.
- **Left in English on purpose:** the page itself, and the shop's refusals, so an allergy warning is the same sentence everywhere.
- **Checked:** 834 tests pass (7 new), and a Hinglish order in the browser on my computer. The AI's own Hinglish is not checked live yet.
- **AI helped with:** the idea is mine; Claude wrote the code, the Hinglish sentences and the tests.

### 2026-12-26 23:07 · T14 Language, tried live
- **Checked live:** the choice is saved, Genie answers English messages in Hinglish, and all 13 safety checks pass.
- **What broke:** back on English in the same chat, the AI went on in Hinglish, because it copied its earlier answers. It also asked
  "Order place kar doon?" before there was an order card. No order was placed by that: the code still wants a card and a yes.
- **Fixed:** two clearer sentences in the AI's instructions.
- **AI helped with:** Claude found both in a live test and changed the sentences.
