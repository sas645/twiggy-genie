package com.twiggy.mcp;

import com.twiggy.cart.CartService;
import com.twiggy.cart.CartView;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** The cart for AI assistants. The rules are in CartService, so asking nicely changes nothing here. */
@Component
class CartTools {

    private static final String DISH_ID = "id from search_restaurants or get_menu, like D0001";

    private final ToolRunner tools;
    private final CartService carts;

    CartTools(ToolRunner tools, CartService carts) {
        this.tools = tools;
        this.carts = carts;
    }

    @McpTool(name = "add_to_cart", generateOutputSchema = true,
            description = "Add a dish to the cart. A dish already in the cart gets this quantity added. The server refuses the "
                    + "user's allergens, dishes outside their diet, closed restaurants, other cities and a second restaurant. "
                    + "If it refuses, say why and offer something else; never look for a way around it.",
            annotations = @McpTool.McpAnnotations(title = "Add to cart", readOnlyHint = false, destructiveHint = false,
                    idempotentHint = false, openWorldHint = false))
    CartView addToCart(CallToolRequest request,
                       @McpToolParam(description = DISH_ID) String dish_id,
                       @McpToolParam(required = false, description = "1 to 50; 1 if left out") Integer quantity) {
        return tools.run(request, userId -> carts.add(userId, dish_id, quantity));
    }

    @McpTool(name = "update_cart_item", generateOutputSchema = true,
            description = "Set how many of a dish are in the cart (it replaces the number, it doesn't add). 0 removes the dish.",
            annotations = @McpTool.McpAnnotations(title = "Change quantity", readOnlyHint = false, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    CartView updateCartItem(CallToolRequest request,
                            @McpToolParam(description = DISH_ID) String dish_id,
                            @McpToolParam(description = "the new number, 0 to 50") Integer quantity) {
        return tools.run(request, userId -> carts.update(userId, dish_id, quantity));
    }

    @McpTool(name = "view_cart", generateOutputSchema = true,
            description = "The cart now: dishes, quantities, total, minutes to the door and warnings.",
            annotations = @McpTool.McpAnnotations(title = "View cart", readOnlyHint = true, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    CartView viewCart(CallToolRequest request) {
        return tools.run(request, carts::view);
    }
}
