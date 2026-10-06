//package com.example.caltrack.controller;
//
//import com.example.caltrack.dto.registeruserDto;
//import com.example.caltrack.dto.showuserDto;
//import com.example.caltrack.services.UserService;
//import jakarta.validation.Valid;
//import lombok.AllArgsConstructor;
//import org.springframework.http.HttpStatus;
//import org.springframework.http.ResponseEntity;
//import org.springframework.web.bind.annotation.*;
//
//import java.util.List;
//
//@AllArgsConstructor
//@RestController
//@RequestMapping("/api/v1/users")
//public class UserController {
//
//    private final UserService userService;
//
//    @GetMapping
//    public ResponseEntity<List<showuserDto>> showuser() {
//        return ResponseEntity.status(HttpStatus.OK).body(userService.showuser());
//    }
//
//    @PostMapping
//    public ResponseEntity<registeruserDto> createuser(@Valid @RequestBody registeruserDto registeruserdto) {
//        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createuser(registeruserdto));
//    }
//
//    @DeleteMapping("/{username}")
//    public ResponseEntity<showuserDto> deleteuser(@PathVariable String username) {
//        return ResponseEntity.ok(userService.deleteuser(username));
//    }
//}