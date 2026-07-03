package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * ParamPosAccount.
 *
 * <p>Account credentials for the Param payment gateway.</p>
 * <p>Uses a GUID-based secret key for API authentication.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseAccount
 */
public class ParamPosAccount extends AbstractBaseAccount {
    private final String clientId;

    private final String username;

    private final String password;

    private final String secretKey;

    public ParamPosAccount(Enums.Language language, String clientId, String username,
                           String password, String secretKey) {
        super(language);
        this.clientId = clientId;
        this.username = username;
        this.password = password;
        this.secretKey = secretKey;
    }

    public String getClientId() {
        return clientId;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getSecretKey() {
        return secretKey;
    }

    /**
     * ParamPosAccount builder.
     *
     * @see ParamPosAccount
     */
    public static class Builder {
        private Enums.Language language = Enums.Language.TR;
        private String clientId;
        private String username;
        private String password;
        private String secretKey;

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

        public Builder password(String password) {
            this.password = password;
            return this;
        }

        public Builder secretKey(String secretKey) {
            this.secretKey = secretKey;
            return this;
        }

        /**
         * Build ParamPosAccount.
         *
         * @return ParamPosAccount
         * @throws MissingParameterException if required parameters are missing
         */
        public ParamPosAccount build() {
            if (clientId == null) throw new MissingParameterException("Client ID (CLIENT_CODE) is required.");
            if (username == null) throw new MissingParameterException("Username (CLIENT_USERNAME) is required.");
            if (password == null) throw new MissingParameterException("Password (CLIENT_PASSWORD) is required.");
            if (secretKey == null) throw new MissingParameterException("Secret key (GUID) is required.");
            return new ParamPosAccount(language, clientId, username, password, secretKey);
        }
    }
}
