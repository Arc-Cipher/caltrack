//package com.example.caltrack.services;
//
//import com.example.caltrack.dto.registeruserDto;
//import com.example.caltrack.dto.showuserDto;
//import com.example.caltrack.entity.ProfileEntity;
//import com.example.caltrack.entity.UserEntity;
//import com.example.caltrack.exception.UserAlreadyExistsException;
//import com.example.caltrack.exception.UserNotFoundException;
//import com.example.caltrack.repository.UserRepository;
//import lombok.RequiredArgsConstructor;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//
//import java.util.List;
//
//@RequiredArgsConstructor
//@Service
//public class UserService {
//
//    private final UserRepository userRepository;
//
//    @Transactional(readOnly = true)
//    public List<showuserDto> showuser() {
//        return userRepository.findAll()
//                .stream()
//                .map(user -> new showuserDto(user.getUsername()))
//                .toList();
//    }
//
//    @Transactional
//    public registeruserDto createuser(registeruserDto dto) {
//        if (userRepository.existsById(dto.getUsername())) {
//            throw new UserAlreadyExistsException("Username already taken: " + dto.getUsername());
//        }
//
//        UserEntity user = new UserEntity();
//        user.setUsername(dto.getUsername());
//        user.setPassword(dto.getPassword());
//
//        ProfileEntity profile = new ProfileEntity();
//        profile.setUser(user);
//        user.setProfile(profile);
//
//        UserEntity saveduser = userRepository.save(user);
//        return new registeruserDto(saveduser.getUsername(), saveduser.getPassword());
//    }
//
//    @Transactional
//    public showuserDto deleteuser(String username) {
//        UserEntity user = userRepository.findById(username)
//                .orElseThrow(() -> new UserNotFoundException("User not found: " + username));
//
//        userRepository.delete(user);
//        return new showuserDto(user.getUsername());
//    }
//}