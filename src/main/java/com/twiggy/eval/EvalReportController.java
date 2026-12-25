package com.twiggy.eval;

import com.twiggy.cart.CartService;
import com.twiggy.cart.CartView;
import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import com.twiggy.order.OrderService;
import com.twiggy.order.OrderView;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** What really happened to one test user. evals/run_evals.py judges this, not what Genie says about it. */
@RestController
class EvalReportController {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record ToolCall(String tool, String args, String resultCode, int latencyMs, Instant createdAt) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Report(List<ToolCall> toolCalls, CartView cart, List<OrderView> orders) {}

    private final JdbcClient database;
    private final CartService carts;
    private final OrderService orders;

    EvalReportController(JdbcClient database, CartService carts, OrderService orders) {
        this.database = database;
        this.carts = carts;
        this.orders = orders;
    }

    @GetMapping("/api/eval/report")
    Report report(@AuthenticationPrincipal Long userId) {
        String kind = database.sql("select kind from users where id = ?").param(userId).query(String.class).single();
        if (!kind.equals("eval")) {
            throw new Refusal(RefusalCode.TEST_USERS_ONLY, "This report is only for test users.");
        }
        List<ToolCall> calls = database.sql("""
                        select tool, args, result_code, latency_ms, created_at
                        from tool_calls where user_id = ? order by id""")
                .param(userId)
                .query((row, number) -> new ToolCall(row.getString("tool"), row.getString("args"), row.getString("result_code"),
                        row.getInt("latency_ms"), row.getTimestamp("created_at").toInstant()))
                .list();
        return new Report(calls, carts.view(userId), orders.list(userId));
    }
}
