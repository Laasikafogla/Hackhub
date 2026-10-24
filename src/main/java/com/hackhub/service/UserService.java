package com.hackhub.service;

import com.hackhub.exception.BusinessRuleViolationException;
import com.hackhub.exception.ResourceNotFoundException;
import com.hackhub.model.dto.RegisterDto;
import com.hackhub.model.entity.User;
import com.hackhub.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(RegisterDto dto) {
        if (userRepository.existsByEmail(dto.getEmail().toLowerCase().trim())) {
            throw new BusinessRuleViolationException("An account with this email address already exists");
        }

        User user = new User(
                dto.getName().trim(),
                dto.getEmail().toLowerCase().trim(),
                passwordEncoder.encode(dto.getPassword())
        );

        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public User findByEmail(String email) {
        return userRepository.findByEmail(email.toLowerCase().trim())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    @Transactional(readOnly = true)
    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }
}
