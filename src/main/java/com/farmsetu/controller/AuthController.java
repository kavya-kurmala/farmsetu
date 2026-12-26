package com.farmsetu.controller;

import com.farmsetu.dto.AuthDtos.*;
import com.farmsetu.dto.CommonDtos.MessageResponse;
import com.farmsetu.dto.CommonDtos.UserDto;
import com.farmsetu.entity.User;
import com.farmsetu.exception.ApiException;
import com.farmsetu.security.CustomUserDetails;
import com.farmsetu.service.AuthService;
import com.farmsetu.service.LoginAttemptService;
import com.farmsetu.service.Mappers;
import com.farmsetu.service.ProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final ProfileService profileService;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository contextRepository;
    private final LoginAttemptService attempts;

    public AuthController(AuthService authService, ProfileService profileService,
                          AuthenticationManager authenticationManager,
                          SecurityContextRepository contextRepository, LoginAttemptService attempts) {
        this.authService = authService;
        this.profileService = profileService;
        this.authenticationManager = authenticationManager;
        this.contextRepository = contextRepository;
        this.attempts = attempts;
    }

    @PostMapping("/register")
    public ResponseEntity<UserDto> register(@Valid @RequestBody RegisterRequest req,
                                            HttpServletRequest request, HttpServletResponse response) {
        User user = authService.register(req);
        // sign the new user in straight away
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getMobile(), req.password()));
        establishSession(auth, request, response);
        return ResponseEntity.status(HttpStatus.CREATED).body(Mappers.user(user));
    }

    @PostMapping("/login")
    public UserDto login(@Valid @RequestBody LoginRequest req,
                         HttpServletRequest request, HttpServletResponse response) {
        String id = req.identifier().trim();
        if (attempts.isLocked(id)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many wrong attempts. Please try again after 15 minutes.");
        }
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(id, req.password()));
        } catch (DisabledException e) {
            throw ApiException.forbidden("Your account has been blocked. Please contact the FarmSetu admin.");
        } catch (BadCredentialsException e) {
            attempts.recordFailure(id);
            throw ApiException.unauthorized("Incorrect mobile number / e-mail or password.");
        } catch (AuthenticationException e) {
            attempts.recordFailure(id);
            throw ApiException.unauthorized("Could not log you in. Please check your details.");
        }
        attempts.recordSuccess(id);
        establishSession(auth, request, response);
        CustomUserDetails details = (CustomUserDetails) auth.getPrincipal();
        return profileService.get(details.getId()).user();
    }

    /** Never fails: tells the front end whether someone is logged in (used by every page's navbar). */
    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal CustomUserDetails me) {
        if (me == null) {
            return new MeResponse(false, null);
        }
        return new MeResponse(true, profileService.get(me.getId()).user());
    }

    private void establishSession(Authentication auth, HttpServletRequest request, HttpServletResponse response) {
        if (request.getSession(false) != null) {
            request.changeSessionId(); // protects against session fixation
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
    }
}
