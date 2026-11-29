package com.deli.backend.user;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.AuthenticatedUser;
import com.deli.backend.user.dtos.UserResponse;
import com.deli.backend.user.entities.User;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/current")
    public ResponseEntity<UserResponse> current(@AuthenticationPrincipal AuthenticatedUser user) {
        User currentUser = this.userService.findById(user.id()).orElseThrow();
        return ResponseEntity.ok(UserResponse.from(currentUser));
    }

    @PostMapping("/test")
    public String postMethodName() {
        return "Valid";
    }

}
