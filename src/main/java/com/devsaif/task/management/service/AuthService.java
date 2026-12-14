package com.devsaif.task.management.service;


import com.devsaif.task.management.dto.response.AuthResponse;
import com.devsaif.task.management.dto.request.LoginRequest;
import com.devsaif.task.management.dto.request.RegisterRequest;
import com.devsaif.task.management.dto.response.UserResponse;

public interface AuthService {

    UserResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}
