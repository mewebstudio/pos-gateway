package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * EstPosAccount.
 *
 * <p>Account credentials for the Payten (Asseco) EST POS gateway.</p>
 * <p>Used by: Akbank (legacy), TEB, Finansbank (legacy), Halkbank, and others.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseAccount
 */
public class EstPosAccount extends AbstractBaseAccount {
    private final String clientId;

    private final String storeKey;

    private final String username;

    private final String password;

    public EstPosAccount(Enums.Language language, String clientId, String storeKey,
                         String username, String password) {
        super(language);
        this.clientId = clientId;
        this.storeKey = storeKey;
        this.username = username;
        this.password = password;
    }

    public String getClientId() {
        return clientId;
    }

    public String getStoreKey() {
        return storeKey;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    /**
     * EstPosAccount builder.
     *
     * @see EstPosAccount
     */
    public static class Builder {
        private Enums.Language language = Enums.Language.TR;
        private String clientId;
        private String storeKey;
        private String username;
        private String password;

        public Builder language(Enums.Language language) {
            this.language = language;
            return this;
        }

        public Builder clientId(String clientId) {
            this.clientId = clientId;
            return this;
        }

        public Builder storeKey(String storeKey) {
            this.storeKey = storeKey;
            return this;
        }

        public Builder username(String username) {
            this.username = username;
            return this;
        }

        public Builder password(String password) {
            this.password = password;
            return this;
        }

        /**
         * Build EstPosAccount.
         *
         * @return EstPosAccount
         * @throws MissingParameterException if required parameters are missing
         */
        public EstPosAccount build() {
            if (clientId == null) throw new MissingParameterException("Client ID is required.");
            if (storeKey == null) throw new MissingParameterException("Store key is required.");
            if (username == null) throw new MissingParameterException("Username is required.");
            if (password == null) throw new MissingParameterException("Password is required.");
            return new EstPosAccount(language, clientId, storeKey, username, password);
        }
    }
}
