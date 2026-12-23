package com.proyecto.resource.domain;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** Un espacio reservable (RN-RES-01). El id es un UUID en texto. */
@Document("spaces")
public class Space {

    @Id
    private String id;

    /** Edición optimista: dos administradores editando a la vez no se pisan (el segundo recibe 409). */
    @Version
    private Long version;

    /**
     * RN-RES-01: único sin distinguir mayúsculas. Lo garantiza el índice (collation de fuerza 2), no una consulta
     * previa, así la carrera entre dos altas iguales también termina en un solo espacio.
     */
    @Indexed(name = "uk_spaces_name_ci", unique = true, collation = "{ 'locale': 'es', 'strength': 2 }")
    private String name;

    private SpaceType type;
    private int capacity;
    private long pricePerHour;
    private String timezone;
    private Map<DayOfWeek, List<TimeRange>> schedule;
    private Map<String, Object> attributes;
    private SpaceStatus status;

    protected Space() {
        // para Spring Data
    }

    public Space(String id, SpaceData data) {
        this.id = id;
        this.type = data.type();
        this.status = SpaceStatus.ACTIVE;
        apply(data);
    }

    private void apply(SpaceData data) {
        this.name = data.name();
        this.capacity = data.capacity();
        this.pricePerHour = data.pricePerHour();
        this.timezone = data.timezone();
        this.schedule = data.schedule();
        this.attributes = data.attributes();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public SpaceType getType() {
        return type;
    }

    public int getCapacity() {
        return capacity;
    }

    public long getPricePerHour() {
        return pricePerHour;
    }

    public String getTimezone() {
        return timezone;
    }

    public Map<DayOfWeek, List<TimeRange>> getSchedule() {
        return schedule;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    public SpaceStatus getStatus() {
        return status;
    }
}
