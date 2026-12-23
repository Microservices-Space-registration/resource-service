package com.proyecto.resource.service;

import com.proyecto.resource.domain.Space;
import com.proyecto.resource.domain.SpaceData;
import com.proyecto.resource.repository.SpaceRepository;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
public class SpaceService {

    private final SpaceRepository spaces;

    public SpaceService(SpaceRepository spaces) {
        this.spaces = spaces;
    }

    /** RN-RES-01: el espacio nace ACTIVE. La unicidad del nombre la decide el índice de MongoDB. */
    public Space create(SpaceData data) {
        try {
            return spaces.insert(new Space(UUID.randomUUID().toString(), data));
        } catch (DuplicateKeyException e) { // dos altas simultáneas del mismo nombre: gana el índice único
            throw new SpaceNameAlreadyExistsException();
        }
    }
}
