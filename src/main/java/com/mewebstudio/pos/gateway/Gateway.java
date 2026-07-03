package com.mewebstudio.pos.gateway;

import com.mewebstudio.pos.model.account.IAccount;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the name and account class of a gateway implementation.
 *
 * <p>Applied to every concrete gateway class so that {@link AbstractBaseGateway#getName()}
 * can resolve the gateway name without a per-class override, and so that external
 * configuration can instantiate the correct {@link IAccount} subtype without a
 * hard-coded switch.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Gateway {
    /**
     * Human-readable gateway identifier (e.g. {@code "EstPos"}, {@code "GarantiPos"}).
     *
     * @return gateway name
     */
    String name();

    /**
     * The {@link IAccount} implementation required by this gateway.
     *
     * @return account class
     */
    Class<? extends IAccount> accountClass();
}
