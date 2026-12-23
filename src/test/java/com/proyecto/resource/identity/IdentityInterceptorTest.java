package com.proyecto.resource.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

class IdentityInterceptorTest {

    private static final String ID = "3f2b8c1e-5d4a-4e6b-9c7d-1a2b3c4d5e6f";

    /** Un controlador mínimo: una lectura abierta a cualquier identidad y una operación solo de ADMIN. */
    static class Dummy {
        public void leer() {
        }

        @AdminOnly
        public void escribir() {
        }
    }

    private final IdentityInterceptor interceptor = new IdentityInterceptor();

    private static MockHttpServletRequest request(String id, String role) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (id != null) {
            request.addHeader(CurrentUser.ID_HEADER, id);
        }
        if (role != null) {
            request.addHeader(CurrentUser.ROLE_HEADER, role);
        }
        return request;
    }

    private boolean pre(MockHttpServletRequest request, String method) throws Exception {
        return interceptor.preHandle(request, new MockHttpServletResponse(), new HandlerMethod(new Dummy(), method));
    }

    @Nested
    class Lectura {

        @Test
        void cualquierIdentidadValidaPasa() throws Exception {
            assertThat(pre(request(ID, "USER"), "leer")).isTrue();
            assertThat(pre(request(ID, "ADMIN"), "leer")).isTrue();
        }

        @Test
        void sinCabecerasEs401() {
            assertThatThrownBy(() -> pre(request(null, null), "leer")).isInstanceOf(UnauthorizedException.class);
        }

        @Test
        void soloElRolSinIdEs401() {
            assertThatThrownBy(() -> pre(request(null, "ADMIN"), "leer")).isInstanceOf(UnauthorizedException.class);
        }

        @Test
        void soloElIdSinRolEs401() {
            assertThatThrownBy(() -> pre(request(ID, null), "leer")).isInstanceOf(UnauthorizedException.class);
        }
    }

    @Nested
    class SoloAdministrador {

        @Test
        void adminPasa() throws Exception {
            assertThat(pre(request(ID, "ADMIN"), "escribir")).isTrue();
        }

        @Test
        void userEs403() {
            assertThatThrownBy(() -> pre(request(ID, "USER"), "escribir")).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void sinIdentidadEs401NoEs403() {
            assertThatThrownBy(() -> pre(request(null, null), "escribir")).isInstanceOf(UnauthorizedException.class);
        }
    }

    @Test
    void unManejadorQueNoEsUnMetodoDeControladorTambienExigeIdentidad() throws Exception {
        assertThat(interceptor.preHandle(request(ID, "USER"), new MockHttpServletResponse(), new Object())).isTrue();
        assertThatThrownBy(() -> interceptor.preHandle(request(null, null), new MockHttpServletResponse(), new Object()))
                .isInstanceOf(UnauthorizedException.class);
    }
}
