package com.example.network;

import com.example.network.entity.User;
import com.example.network.entity.enums.UserRole;
import com.example.network.repository.UserRepository;
import com.example.network.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

@SpringBootTest
class AdminRoleTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        ensureUser("admin_test", UserRole.ADMIN);
        ensureUser("user_test", UserRole.USER);
        adminToken = jwtUtil.generateToken("admin_test", UserRole.ADMIN);
        userToken = jwtUtil.generateToken("user_test", UserRole.USER);
    }

    private void ensureUser(String username, UserRole role) {
        if (userRepository.findByUsername(username).isEmpty()) {
            User u = new User();
            u.setUsername(username);
            u.setEmail(username + "@example.com");
            u.setPassword(passwordEncoder.encode("pass123456"));
            u.setRole(role);
            userRepository.save(u);
        }
    }

    @Test
    @DisplayName("ADMIN có thể gửi tin nhắn 1-1")
    void testAdminSendDirectMessage() throws Exception {
        String json = "{\"recipient\":\"user_test\", \"content\":\"Hello from admin\"}";

        mockMvc.perform(MockMvcRequestBuilders.post("/api/direct-messages")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andDo(print())
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("ADMIN có quyền nâng cấp role")
    void testChangeRoleAccess() throws Exception {
        User u = userRepository.findByUsername("user_test").get();
        String json = "{\"role\":\"ADMIN\"}";

        mockMvc.perform(MockMvcRequestBuilders.put("/api/admin/users/" + u.getId() + "/role")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andDo(print())
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("USER không có quyền nâng cấp role")
    void testUserCannotAccessAdmin() throws Exception {
        User u = userRepository.findByUsername("admin_test").get();
        String json = "{\"role\":\"USER\"}";
        
        mockMvc.perform(MockMvcRequestBuilders.put("/api/admin/users/" + u.getId() + "/role")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andDo(print())
                .andExpect(status().isForbidden());
    }
}
