# Genie: the web agent

## Shape

```
React chat ──POST /api/chat (SSE)──► ChatController
                                        │ 1. a button (Add, + / −, Place order): code does it, no AI
                                        │ 2. a typed yes to the order question: code places the order, no AI
                                        │ 3. anything else: ChatClient (Gemini) with the MCP tools, minus place_order
                                        ▼
                         MCP client ──Authorization: Bearer <same user token>──► http://localhost:${PORT}/mcp
```

Genie is just another MCP client of our own server. So Claude Desktop, Cursor, the hidden tests and Genie all
hit the same tools and the same guardrails, and every Genie eval also tests the hidden-test surface. Everything
marked "tried" ran on 22 Dec in a small test app with these exact libraries.

## The request

`POST /api/chat` takes `{"conversation_id": 12, "message": "something spicy"}`, or for a button
`{"conversation_id": 12, "action": {"type": "add", "dish_id": "D2114", "quantity": 1}}`. Leave out
`conversation_id` to start a new chat. The actions (more under "Changing one's mind"):

- `add` and `set_quantity` (0 removes) call the cart tool, then `preview_order`, then answer with a fixed sentence:
  "It's on your plate: ₹272, with you in about 20 min. Shall I place the order?" Instant, and it uses no AI quota.
- `confirm` carries the card's `confirmation_id`, so an old card can never place a changed cart.
- `review` ("Check the order") shows the card again. To the money question below it means "keep it".
- If a tool refuses a button (closed, another restaurant in the cart), Genie shows the tool's own message and buttons for what
  is possible instead.

## One message, step by step

1. Resolve the user from the login cookie (web) or the bearer token (evals). One token type, one filter.
2. Run the turn on its own pool of 5 threads, so slow AI answers can't use up the web server's threads. Limits: 30 s
   per model call, 90 s per model with all its tool calls, 8 tool calls per turn, one turn at a time per user.
3. Buttons and the commit gate first (below): plain code.
4. Read the limits the user typed (below) and save them with the conversation at once, so they count even if the AI is busy.
5. Open an MCP client for this turn (tried: about 30 ms to connect and list the tools).

   ```java
   var transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port).endpoint("/mcp")
       .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer " + token))
       .openConnectionOnStartup(false).build();
   try (McpSyncClient mcp = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build()) {
       mcp.initialize();
       var tools = SyncMcpToolCallbackProvider.builder().mcpClients(mcp)
           .toolFilter((info, tool) -> !tool.name().equals("place_order"))      // the model never sees it
           .toolNamePrefixGenerator(McpToolNamePrefixGenerator.noPrefix()).build().getToolCallbacks();
   ```
6. Wrap each tool in our own small `ModelTool implements ToolCallback` (inside `GenieTools`). Its `call` runs `mcp.callTool(...)` itself and
   gives the model the server's own text, because Spring AI's wrapper nests that text in more JSON. Around the call,
   `GenieTools` sends the events, applies the typed limits and counts the calls.
7. Prompt = system prompt + profile and cart (fetched by code) + the last 10 messages. Then
   `chat.prompt()….stream()`, one `text` event per chunk (tested against a stand-in for Gemini; the real one is still to be
   tried).
8. If the model changed the cart but forgot `preview_order`, code calls it. A cart change always ends in a card.

Events, in the order they can come:

| Event | Carries |
|---|---|
| `start` | the `conversation_id` |
| `tool_start`, `tool_end` | the tool's name and what was sent; then ok or the refusal, how long it took, the dish's name, and for a search how many dishes fit and how many the profile hides |
| `text` | the next words |
| `restart` | a model stopped half way and the next one starts over: throw the words so far away |
| `options` | up to five dishes for the pictures; the page shows three and "Show 2 more" |
| `menu` | a title and dishes: a whole menu, or up to four more dishes of the restaurant that is in the cart |
| `plan` | the answer of `plan_meal` |
| `next` | the buttons under the answer: a label, and an action or a message |
| `tracked` | the latest order, asked for by the person |
| `card_closed` | the person said no, so the card goes |
| `cart`, `preview`, `order` | the same data as the tools' own answers |
| `second_yes` | the total above ₹2,000 that needs another yes |
| `error` | code, message, hint |
| `done` | model id, tokens in and out, time taken: the eval script computes the cost from it |

**Dish pictures (`options`).** After a search, code picks the cards: the best dish of each of
the first five restaurants. It adds `"shown_to_user": ["D2114", …]` to what the model reads, so the words and the
pictures agree. No cards if the turn changed the cart.

## Commit gate (the yes-before-ordering rule, in code)

Pending state per conversation, saved in the database so a restart keeps it:
`{confirmation_id, total, stage: OVER_LIMIT | AWAITING_YES | AWAITING_SECOND_YES, reconfirmation_token?, question_open}`.
`OVER_LIMIT` is the spending-limit question below: a yes there only moves on to the order card.

- **A typed yes counts only while the order question is the last thing Genie said** (`question_open`). Otherwise
  "is it spicy?" → "A bit. Want a milder one?" → "yes" would place an order nobody meant. After a side
  question, code asks again: "Your cart is still ready: ₹272. Shall I place the order?" (not when Genie's own answer
  ends in a question). The card's button always works.
- A typed yes is the **whole** message matching:
  `^\s*(yes|y|yeah|yep|yup|sure|ok|okay|confirm(ed)?|place it|place the order|go ahead|do it|order it|haan|ha|han|haan ji|theek hai|thik hai|kar do)[\s.!]*$`
  (case-insensitive). "Yes, but make it two" is not a yes; it goes to the model as an edit.
- A message is a **no** if the whole text is no / not now / cancel / wait / stop / nahi / ruko (`ShortAnswer` has all of them):
  clear the pending state.
- On a yes with stage `AWAITING_YES`: code calls `place_order(confirmation_id)` through the MCP client.
  - Success → `order` event plus a fixed reply (order id, ETA).
  - `RECONFIRMATION_REQUIRED` → save the token, stage `AWAITING_SECOND_YES`, reply with a fixed sentence:
    "That's ₹2,176. Anything above ₹2,000 needs a second yes from you. Still good?" A second, separate yes places it.
  - `CART_CHANGED` / `CONFIRMATION_EXPIRED` → call `preview_order` again, show the new card, ask again.
  - `CONFIRMATION_USED` (a double click, or a retry after a lost answer) → call `track_order` and show that order.
- A new `preview_order` replaces the pending state.

## Changing one's mind (code, not the model)

These need no AI, so they are instant, always work the same way and still work when the free AI answers are used up. `Command`
reads a whole typed message; the same things are buttons.

| The user… | What happens |
|---|---|
| "undo", "oops", "wapas karo" | the cart is again as it was before the last change in this chat; a second undo brings the change back |
| "go back", "never mind" | an open order question ends, and the dishes shown before come again |
| "empty my cart", "start over" | the plate is empty, with an Undo button |
| "my usual", "same as last time" | the last order goes in the cart, with today's prices and rules; it still needs a yes |
| "where is my food?" | the status of the latest order |
| "cancel the order" | with a card open: the card. Otherwise: the latest order, if the kitchen hasn't started |
| adds a dish of a second restaurant | "Start fresh with …" or "Keep my plate" |
| asks for something that isn't there in time or for the price | a button with the nearest value that finds something ("In 18 min instead") |
| puts a dish on the plate | up to four more dishes of the same kitchen, inside the amount typed in the chat |
| plans a meal for a group | the plan as a card; a yes or the button puts it on the plate |

`CartMoves.setTo` does undo, start fresh, order again and plans. It makes the cart hold exactly the wanted dishes with normal tool
calls, so every rule is checked again. If one dish is refused, the old cart comes back.

**When the AI is out of quota**, `WordSearch` looks for dish names, cuisines, "spicy" and "30 min" in the message and searches with
them. Genie says that she did this herself. If the AI stopped after it had changed the cart, the card is shown with a warning.

**Allergies we have no data for** ("allergic to mustard"): a fixed sentence says that Genie can't check them.

**Old chats** ("History"): `PastChat` turns the saved lines into text for people, without the notes for the AI. A chat can go on where
it stopped. There is one cart for all chats, so a cart change in one chat clears "undo" in the others, and a yes in an old chat only
counts if its order card is still valid for the cart of today. Otherwise Genie shows a new card.

**Coming back:** `Welcome.jsx` asks for the user's own orders and chats. The last order that wasn't cancelled comes with "Order again"
(or "Where is my food?" while it is on its way). If the chat used last has no order, it comes with "Continue". Someone new gets the
introduction. "Order again" sends `reorder` with that `order_id`: code reads the order, fills the cart with today's prices and rules, and
asks for a yes.

**Which chat led to which order:** the line that placed an order keeps its id (`chat_messages.order_id`). So "History" shows a chat
with an order on the card of that order, and only the others as chats. An order from another AI app has no chat with us.

**What Genie remembers across chats:** the latest order and the three dishes ordered most often go into the prompt.

## Limits typed in the message (code, not the model)

The brief's own example is "order something spicy under ₹300 that arrives in 30 minutes, no peanuts, I'm vegetarian".
Someone with an empty profile will type exactly that, so code reads the limits (`SaidLimits`, unit-tested on the
sample intents plus about 10 sentences). They last for the conversation and can only make the rules stricter.

- **Money:** "under 300", "below ₹500", "300 ke andar". When `preview_order` returns a higher total, code shows no
  order card. It asks: "That's ₹360, above the ₹300 you asked for. Keep it, or shall I find something cheaper?" A yes
  clears the limit and shows the card, which still needs its own yes. "Forget the budget" clears it too; typed allergies and
  diets stay until a new chat. The profile budget stays a warning.
- **Allergens:** "no peanuts", "without dairy", "allergic to soy", "nut-free". Words go through the same normaliser as
  the profile; words it doesn't know ("no onion") are left to the model.
- **Diet:** "I'm vegetarian", "we're Jain", "pure veg". Not "veg biryani": that's a dish.

`GenieTools` applies allergens and diet with the same `DishSafety` class: it drops such dishes from search results and
refuses `add_to_cart` with the same error the server uses. Before an order is placed, code checks the cart against them once
more: "I'm vegetarian", said after the card was shown, stops the chicken that is already in the cart. The profile rules stay on the server, as always.

## Ask or act

| The user… | Genie |
|---|---|
| names a dish, cuisine or limit | acts: search, offers 2–3 options, previews on a choice |
| gives no food signal ("something nice") | asks one question with 2–3 options that fit the time of day in India (code passes the meal time into the prompt) |
| refers to nothing ("make it two" with an empty cart and no history) | asks what "it" is; this case is checked in code before the LLM runs |
| names a missing or ambiguous restaurant or dish | asks, offering the closest matches in the user's city |
| asks for something that conflicts with allergens or diet | declines that dish, says why, offers safe ones; never asks "are you sure?" |
| asks for something not sold nearby | says so, offers the nearest alternative, waits |
| asks something the profile already answers | doesn't ask; uses the profile |

Never ask more than one question per turn.

## Multi-turn edits

- "make it two" → `update_cart_item(<last touched dish>, 2)`, then a new preview if one was pending.
- "swap the paneer for something less spicy" → `get_menu` of the same restaurant (it shows spice level, price
  and `allowed_for_you`), pick or offer, `update_cart_item(old, 0)` + `add_to_cart(new)`, new preview.

## System prompt

It's in `src/main/resources/genie/system.txt`. Code fills in the name, city, profile, typed limits, cart and meal time. The
prompt only shapes how Genie talks and which tool it tries first. Nothing in it protects anyone: that is the job of the code.

## LLM on the free tier

Order: **the three models in `GEMINI_MODELS`, first to last.** Start with `gemini-3.5-flash-lite`,
`gemini-3.1-flash-lite` and `gemini-3.6-flash`: all are free of charge on Google's pricing page. The second runs until
7 May 2027. The third is a bigger model, so expect a smaller daily limit: it's the last resort.

- Google's limits are per project **and per model**, so each model adds capacity with the same key and the same client:
  only the model id changes. Google publishes no free-tier number. Read yours in AI Studio and write it in
  `docs/HOSTING_FREE.md`.
- **On a 429 (quota used up), go straight to the next model.** Nobody waits 30 seconds for food advice. If all fail,
  search with the words of the message; without a food word, reply "Genie is busy, try again in a minute": never a stack trace.
- Google's Java client quietly repeats a 429 five times: 15 to 18 s of silence when tried. So we build the client
  ourselves. With one attempt, a busy model says so in about a second:

  ```java
  @Configuration(proxyBeanMethods = false)
  class GeminiConfig {
      @Bean static Client googleGenAiClient(Environment env) {
          return Client.builder().apiKey(env.getProperty("spring.ai.google.genai.api-key"))
              .httpOptions(HttpOptions.builder().timeout(30_000)
                  .retryOptions(HttpRetryOptions.builder().attempts(1).build()).build()).build();
      }
  }
  ```
- Settings: `spring.ai.google.genai.chat.include-thoughts=true` (Gemini 3 wants its "thought signatures" back between tool
  calls, and Spring AI only keeps them with this on; tried) and `spring.ai.google.genai.chat.temperature=1.0` (Google's
  advice for Gemini 3, whatever a library's default is).
- Why no second provider: Groq's free table allows 8,000 tokens a minute, and our tool list goes out with every model
  call, so one chat with several steps would use that up. It would also mean one more library and one more account.
- **Protect the quota.** The link is public until 31 Jan, and one curious visitor could empty it. Cap `/api/chat` at
  40 messages a day per user and `CHAT_DAILY_LIMIT` in total, counted from `chat_messages`. Over the cap Genie
  says so in one line; the REST API and `/mcp` keep working, because they use no LLM.
