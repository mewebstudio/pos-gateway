package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.config.GatewayConfig;
import com.mewebstudio.pos.crypt.EstV3PosCrypt;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.mapper.request.EstV3PosRequestDataMapper;
import com.mewebstudio.pos.mapper.response.EstV3PosResponseDataMapper;
import com.mewebstudio.pos.model.account.EstPosAccount;

/**
 * EstV3PosGateway.
 *
 * <p>Payment gateway implementation for Payten (Asseco) EST POS V3 system.</p>
 * <p>Identical to {@link EstPosGateway} in all API operations but uses SHA-512 hashing
 * with sorted, pipe-escaped parameters instead of plain SHA-1.</p>
 *
 * <p>Supported payment models: same as {@link EstPosGateway}.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see EstPosGateway
 * @see EstPosAccount
 * @see EstV3PosCrypt
 * @see EstV3PosRequestDataMapper
 * @see EstV3PosResponseDataMapper
 */
@Gateway(name = "EstV3Pos", accountClass = EstPosAccount.class)
public final class EstV3PosGateway extends EstPosGateway {
    /**
     * Constructs the gateway with the given configuration.
     *
     * @param config gateway configuration (must use {@link EstPosAccount})
     */
    public EstV3PosGateway(GatewayConfig config) {
        super(config,
                new EstV3PosRequestDataMapper(new EstV3PosCrypt()),
                new EstV3PosResponseDataMapper());
    }

    /**
     * {@inheritDoc}
     *
     * <p>Returns {@link EstV3PosCrypt} for 3D hash verification.</p>
     */
    @Override
    protected ICrypt getCryptInstance() {
        return new EstV3PosCrypt();
    }
}
