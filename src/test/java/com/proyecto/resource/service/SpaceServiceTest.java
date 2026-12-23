package com.proyecto.resource.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.proyecto.resource.domain.ScheduleRules;
import com.proyecto.resource.domain.Space;
import com.proyecto.resource.domain.SpaceData;
import com.proyecto.resource.domain.SpaceStatus;
import com.proyecto.resource.domain.SpaceType;
import com.proyecto.resource.domain.TimeRange;
import com.proyecto.resource.repository.SpaceRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;

@ExtendWith(MockitoExtension.class)
class SpaceServiceTest {

    @Mock SpaceRepository repository;

    private static SpaceData data() {
        return new SpaceData("Sala Andes", SpaceType.MEETING_ROOM, 10, 50000L, "America/Bogota",
                ScheduleRules.normalize(Map.of("MONDAY", List.of(new TimeRange("08:00", "20:00")))),
                Map.of("proyector", true));
    }

    private SpaceService service() {
        return new SpaceService(repository);
    }

    @Nested
    class Crear {

        @Test
        void US_RES_01_CA1_elEspacioNaceActivoConUnUuidNuevoYLosDatosRecibidos() {
            when(repository.insert(any(Space.class))).thenAnswer(call -> call.getArgument(0));

            Space created = service().create(data());

            ArgumentCaptor<Space> saved = ArgumentCaptor.forClass(Space.class);
            verify(repository).insert(saved.capture());
            assertThat(saved.getValue()).isSameAs(created);
            assertThat(created.getStatus()).isEqualTo(SpaceStatus.ACTIVE);
            assertThat(UUID.fromString(created.getId()).toString()).isEqualTo(created.getId());
            assertThat(created.getName()).isEqualTo("Sala Andes");
            assertThat(created.getType()).isEqualTo(SpaceType.MEETING_ROOM);
            assertThat(created.getCapacity()).isEqualTo(10);
            assertThat(created.getPricePerHour()).isEqualTo(50000L);
            assertThat(created.getTimezone()).isEqualTo("America/Bogota");
            assertThat(created.getSchedule()).hasSize(7);
            assertThat(created.getAttributes()).containsEntry("proyector", true);
        }

        @Test
        void cadaAltaGeneraUnIdDistinto() {
            when(repository.insert(any(Space.class))).thenAnswer(call -> call.getArgument(0));

            assertThat(service().create(data()).getId()).isNotEqualTo(service().create(data()).getId());
        }

        @Test
        void US_RES_01_CA4_laCarreraEnElIndiceUnicoSeConvierteEnNombreDuplicado() {
            when(repository.insert(any(Space.class))).thenThrow(new DuplicateKeyException("E11000 duplicate key"));

            assertThatThrownBy(() -> service().create(data())).isInstanceOf(SpaceNameAlreadyExistsException.class)
                    .hasMessage("Ya existe un espacio con ese nombre");
        }

        @Test
        void unFalloDeLaBaseDeDatosNoSeDisfrazaDeNombreDuplicado() {
            when(repository.insert(any(Space.class))).thenThrow(new DataAccessResourceFailureException("sin conexión"));

            assertThatThrownBy(() -> service().create(data())).isInstanceOf(DataAccessResourceFailureException.class);
        }
    }
}
