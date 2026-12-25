package com.twiggy.mcp;

import com.twiggy.catalog.CatalogService;
import com.twiggy.catalog.Menu;
import com.twiggy.catalog.SearchFilters;
import com.twiggy.catalog.SearchResult;
import com.twiggy.profile.ProfileService;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** Searching and menus for AI assistants. The descriptions are all an assistant knows about a tool. */
@Component
class CatalogTools {

    private static final String SPICE = "0 none to 5 very hot; spicy usually means spice_min 3";

    private final ToolRunner tools;
    private final CatalogService catalog;
    private final ProfileService profiles;

    CatalogTools(ToolRunner tools, CatalogService catalog, ProfileService profiles) {
        this.tools = tools;
        this.catalog = catalog;
        this.profiles = profiles;
    }

    @McpTool(name = "search_restaurants", generateOutputSchema = true,
            description = "Find dishes the signed-in user can order now: open restaurants in their city, and only dishes that "
                    + "fit their diet and allergens (hidden_by_profile counts what was left out and why). Returns the "
                    + "best-rated restaurants with up to 5 matching dishes each. Set only the filters the user asked for. "
                    + "If nothing matches, tell the user which limit to relax; don't drop it yourself.",
            annotations = @McpTool.McpAnnotations(title = "Search dishes", readOnlyHint = true, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    SearchResult searchRestaurants(
            CallToolRequest request,
            @McpToolParam(required = false, description = "dish or cuisine words, like paneer or biryani; it never matches "
                    + "restaurant names, and words like spicy, light, quick or jain find nothing: leave them out and use the "
                    + "other arguments") String query,
            @McpToolParam(required = false, description = "words from a restaurant's name") String restaurant_name,
            @McpToolParam(required = false, description = "one of Biryani, Chinese, Desserts, Healthy, North Indian, Seafood, "
                    + "South Indian, Street Food") String cuisine,
            @McpToolParam(required = false, description = "true: only vegetarian dishes") Boolean veg_only,
            @McpToolParam(required = false, description = "highest price of one dish, in rupees") Integer max_price,
            @McpToolParam(required = false, description = "lowest rating of the restaurant, 0 to 5") Double min_rating,
            @McpToolParam(required = false, description = "longest time to the door: cooking plus travel") Integer max_eta_minutes,
            @McpToolParam(required = false, description = SPICE) Integer spice_min,
            @McpToolParam(required = false, description = SPICE) Integer spice_max,
            @McpToolParam(required = false, description = "true: also show closed restaurants, which take no orders")
                    Boolean include_closed,
            @McpToolParam(required = false, description = "how many restaurants: 5 if left out, at most 20") Integer limit) {
        var filters = new SearchFilters(query, restaurant_name, cuisine, veg_only, max_price, min_rating, max_eta_minutes,
                spice_min, spice_max, include_closed, limit);
        return tools.run(request, userId -> catalog.search(filters, profiles.of(userId)));
    }

    @McpTool(name = "get_menu", generateOutputSchema = true,
            description = "All 25 dishes of one restaurant, each with allowed_for_you. Never offer a dish where it is false: "
                    + "blocked_reasons says why.",
            annotations = @McpTool.McpAnnotations(title = "Get menu", readOnlyHint = true, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    Menu getMenu(CallToolRequest request,
                 @McpToolParam(description = "id from search_restaurants, like R001") String restaurant_id) {
        return tools.run(request, userId -> catalog.menu(restaurant_id, profiles.of(userId)));
    }
}
