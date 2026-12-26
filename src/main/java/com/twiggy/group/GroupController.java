package com.twiggy.group;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Group orders over plain HTTP. Everyone signs in, a guest too: without a profile we couldn't check anyone's allergies. */
@RestController
@RequestMapping("/api/group-orders")
class GroupController {

    record Wanted(Integer quantity, String person) {}

    private final GroupService groups;

    GroupController(GroupService groups) {
        this.groups = groups;
    }

    @PostMapping
    GroupView open(@AuthenticationPrincipal Long userId) {
        return groups.open(userId);
    }

    @GetMapping("/mine")
    ResponseEntity<GroupView> mine(@AuthenticationPrincipal Long userId) {
        return groups.mine(userId).map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @DeleteMapping("/mine")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@AuthenticationPrincipal Long userId) {
        groups.close(userId);
    }

    @GetMapping("/{code}")
    GroupView view(@AuthenticationPrincipal Long userId, @PathVariable String code) {
        return groups.view(code, userId);
    }

    @PutMapping("/{code}/dishes/{dishId}")
    GroupView want(@AuthenticationPrincipal Long userId, @PathVariable String code, @PathVariable String dishId,
                   @RequestBody Wanted wanted) {
        return groups.want(code, userId, wanted.person(), dishId, wanted.quantity());
    }
}
