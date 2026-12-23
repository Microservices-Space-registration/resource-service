package com.proyecto.resource.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CurrentUserTest {

    private static final String ID = "3f2b8c1e-5d4a-4e6b-9c7d-1a2b3c4d5e6f";

    @Nested
    class Valida {

        @Test
        void usuarioConIdYRolConocidos() {
            CurrentUser user = CurrentUser.fromHeaders(ID, "USER");

            assertThat(user.id()).isEqualTo(UUID.fromString(ID));
            assertThat(user.role()).isEqualTo(Role.USER);
            assertThat(user.isAdmin()).isFalse();
        }

        @Test
        void administrador() {
            assertThat(CurrentUser.fromHeaders(ID, "ADMIN").isAdmin()).isTrue();
        }

        @Test
        void borde_elUuidEnMayusculasEsValido() {
            assertThat(CurrentUser.fromHeaders(ID.toUpperCase(), "USER").id()).isEqualTo(UUID.fromString(ID));
        }
    }

    @Nested
    class SinIdentidad {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "abc", "1-1-1-1-1", "3f2b8c1e5d4a4e6b9c7d1a2b3c4d5e6f",
                "3f2b8c1e-5d4a-4e6b-9c7d-1a2b3c4d5e6f ", " 3f2b8c1e-5d4a-4e6b-9c7d-1a2b3c4d5e6f",
                "3f2b8c1e-5d4a-4e6b-9c7d-1a2b3c4d5e6", "3f2b8c1e-5d4a-4e6b-9c7d-1a2b3c4d5e6ff",
                "zf2b8c1e-5d4a-4e6b-9c7d-1a2b3c4d5e6f", "' OR 1=1 --"})
        void idQueNoEsUnUuidEs401(String id) {
            assertThatThrownBy(() -> CurrentUser.fromHeaders(id, "ADMIN")).isInstanceOf(UnauthorizedException.class);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "admin", "User", "SUPERADMIN", "ADMIN ", "USER,ADMIN", "ROLE_ADMIN"})
        void rolDesconocidoOAusenteEs401(String role) {
            assertThatThrownBy(() -> CurrentUser.fromHeaders(ID, role)).isInstanceOf(UnauthorizedException.class);
        }
    }
}
