package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.crypt.ICrypt;

/**
 * EstV3PosRequestDataMapper.
 *
 * <p>Extends {@link EstPosRequestDataMapper} for the EstV3Pos gateway.
 * All business logic is inherited; the only difference between EstPos and EstV3Pos
 * is the cryptographic implementation, which is injected via the constructor.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see EstPosRequestDataMapper
 */
public class EstV3PosRequestDataMapper extends EstPosRequestDataMapper {
    /**
     * Constructs the mapper.
     *
     * @param crypt EstV3Pos-specific hash implementation
     */
    public EstV3PosRequestDataMapper(ICrypt crypt) {
        super(crypt);
    }
}
