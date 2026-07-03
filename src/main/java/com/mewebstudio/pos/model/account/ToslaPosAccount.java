package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * ToslaPosAccount.
 *
 * <p>Account credentials for the Tosla payment gateway.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseAccount
 */
public class ToslaPosAccount extends AbstractBaseAccount {
    private final String clientId;

    private final String username;

    private final String storeKey;

    public ToslaPosAccount(Enums.Language language, String clientId, String username, String storeKey) {
        super(language);
        this.clientId = clientId;
        this.username = username;
        this.storeKey = storeKey;
    }

    public String getClientId() {
        return clientId;
    }

    public String getUsername() {
        return username;
    }

    public String getStoreKey() {
        return storeKey;
    }

    /**
     * ToslaPosAccount builder.
     *
     * @see ToslaPosAccount
     */
    public static class Builder {
        private Enums.Language language = Enums.Language.TR;
        private String clientId;
        private String username;
        private String storeKey;

        public Builder language(Enums.Language language) {
            this.language = language;
            return this;
        }

        public Builder clientId(String clientId) {
            this.clientId = clientId;
            return this;
        }

        public Builder username(String username) {
            this.username = username;
            return this;
        }

        public Builder storeKey(String storeKey) {
            this.storeKey = storeKey;
            return this;
        }

        /**
         * Build ToslaPosAccount.
         *
         * @return ToslaPosAccount
         * @throws MissingParameterException if required parameters are missing
         */
        public ToslaPosAccount build() {
            if (clientId == null) throw new MissingParameterException("Client ID is required.");
            if (username == null) throw new MissingParameterException("Username (API user) is required.");
            if (storeKey == null) throw new MissingParameterException("Store key is required.");
            return new ToslaPosAccount(language, clientId, username, storeKey);
        }
    }
}
