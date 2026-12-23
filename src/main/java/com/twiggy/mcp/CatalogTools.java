package com.twiggy.mcp;

import com.twiggy.catalog.CatalogService;
import com.twiggy.catalog.Menu;
import com.twiggy.profile.ProfileService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
class CatalogTools {

    private final ToolRunner tools;
    private final CatalogService catalog;
    private final ProfileService profiles;

    CatalogTools(ToolRunner tools, CatalogService catalog, ProfileService profiles) {
        this.tools = tools;
        this.catalog = catalog;
        this.profiles = profiles;
    }

    @McpTool(name = "get_menu", generateOutputSchema = true,
            description = "All 25 dishes of one restaurant, each with allowed_for_you. Never offer a dish where it is false: "
                    + "blocked_reasons says why.",
            annotations = @McpTool.McpAnnotations(title = "Get menu", readOnlyHint = true, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    Menu getMenu(@McpToolParam(description = "id from search_restaurants, like R001") String restaurant_id) {
        return tools.run("get_menu", userId -> catalog.menu(restaurant_id, profiles.of(userId)));
    }
}
