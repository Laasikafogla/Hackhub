package com.hackhub.controller;

import com.hackhub.config.CustomUserDetails;
import com.hackhub.config.SecurityUtils;
import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.model.dto.RegisterDto;
import com.hackhub.model.entity.Event;
import com.hackhub.model.entity.EventMember;
import com.hackhub.service.EventService;
import com.hackhub.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class AuthController {

    private final UserService userService;
    private final EventService eventService;

    public AuthController(UserService userService, EventService eventService) {
        this.userService = userService;
        this.eventService = eventService;
    }

    @GetMapping("/")
    public String index(Model model) {
        List<Event> activeEvents = eventService.getAllEvents();
        model.addAttribute("events", activeEvents);
        model.addAttribute("pageTitle", "Home");
        return "index";
    }

    @GetMapping("/register")
    public String showRegisterForm(Model model, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails != null) {
            return "redirect:/my-events";
        }
        if (!model.containsAttribute("registerDto")) {
            model.addAttribute("registerDto", new RegisterDto());
        }
        model.addAttribute("pageTitle", "Create an Account");
        return "auth/register";
    }

    @PostMapping("/register")
    public String processRegister(@Valid @ModelAttribute("registerDto") RegisterDto registerDto,
                                  BindingResult bindingResult,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("pageTitle", "Create an Account");
            return "auth/register";
        }

        try {
            userService.register(registerDto);
            redirectAttributes.addFlashAttribute("successMessage", "Account created successfully! Please log in.");
            return "redirect:/login";
        } catch (BusinessRuleViolationException ex) {
            bindingResult.rejectValue("email", "error.registerDto", ex.getMessage());
            model.addAttribute("pageTitle", "Create an Account");
            return "auth/register";
        }
    }

    @GetMapping("/login")
    public String showLoginForm(Model model, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails != null) {
            return "redirect:/my-events";
        }
        model.addAttribute("pageTitle", "Log In");
        return "auth/login";
    }

    @GetMapping("/my-events")
    public String myEvents(Model model, @AuthenticationPrincipal CustomUserDetails userDetails) {
        Long currentUserId = userDetails.getId();
        List<EventMember> memberships = eventService.getUserMemberships(currentUserId);
        model.addAttribute("memberships", memberships);
        model.addAttribute("userName", userDetails.getName());
        model.addAttribute("pageTitle", "My Events");
        return "events/my-events";
    }
}
