package com.twiggy.mcp;

import com.twiggy.profile.ProfileService;
import com.twiggy.profile.ProfileView;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

@Component
class ProfileTools {

    private final ToolRunner tools;
    private final ProfileService profiles;

    ProfileTools(ToolRunner tools, ProfileService profiles) {
        this.tools = tools;
        this.profiles = profiles;
    }

    @McpTool(name = "get_profile", generateOutputSchema = true,
            description = "The user's diet, allergens, city, budget and delivery address. The server applies them to every "
                    + "call, so don't ask the user for them.",
            annotations = @McpTool.McpAnnotations(title = "Get profile", readOnlyHint = true, destructiveHint = false,
                    idempotentHint = true, openWorldHint = false))
    ProfileView getProfile(CallToolRequest request) {
        return tools.run(request, userId -> ProfileView.of(profiles.of(userId)));
    }
}
