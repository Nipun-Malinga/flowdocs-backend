package com.nipun.system.stats;

import com.nipun.system.shared.config.SecurityConfig;
import com.nipun.system.shared.filters.JwtAuthenticationFilter;
import com.nipun.system.shared.services.JwtService;
import com.nipun.system.user.UserDetailsServiceImpl;
import com.nipun.system.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = StatsController.class, properties = "client.url=http://localhost:3000")
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, StatsService.class})
class StatsControllerTest {
    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private StatsRepository repository;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    void requiresAuthenticationBeforeReadingCounts() throws Exception {
        mvc.perform(get("/api/stats/sidebar"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(repository);
    }

    @Test
    void returnsAllSidebarCountsForAuthenticatedUserAndIgnoresClientUserId() throws Exception {
        when(repository.getSidebarCounts(7L)).thenReturn(new StatsRepository.SidebarCounts() {
            public long getDocuments() { return 8; }
            public long getFavorites() { return 3; }
            public long getShared() { return 2; }
            public long getTrash() { return 5; }
        });
        var authentication = new UsernamePasswordAuthenticationToken(7L, null,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));

        mvc.perform(get("/api/stats/sidebar").param("userId", "999")
                        .with(authentication(authentication)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documents").value(8))
                .andExpect(jsonPath("$.favorites").value(3))
                .andExpect(jsonPath("$.shared").value(2))
                .andExpect(jsonPath("$.recent").value(8))
                .andExpect(jsonPath("$.trash").value(5));
    }
}
