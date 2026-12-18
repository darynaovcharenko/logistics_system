package ua.kpi.logistics.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import ua.kpi.logistics.entity.AppUser;
import ua.kpi.logistics.repo.UserRepo;

@Component
public class CurrentUser {

    private final UserRepo users;

    public CurrentUser(UserRepo users) {
        this.users = users;
    }

    public AppUser get() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Користувача не знайдено"));
    }
}
