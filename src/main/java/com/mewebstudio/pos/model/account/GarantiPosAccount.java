package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * GarantiPosAccount.
 *
 * <p>Account credentials for the Garanti BBVA payment gateway.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseAccount
 */
public class GarantiPosAccount extends AbstractBaseAccount {
    private final String terminalId;

    private final String merchantId;

    private final String storeKey;

    private final String username;

    private final String password;

    private final String refundUsername;

    private final String refundPassword;

    public GarantiPosAccount(Enums.Language language, String terminalId, String merchantId,
                             String storeKey, String username, String password,
                             String refundUsername, String refundPassword) {
        super(language);
        this.terminalId = terminalId;
        this.merchantId = merchantId;
        this.storeKey = storeKey;
        this.username = username;
        this.password = password;
        this.refundUsername = refundUsername;
        this.refundPassword = refundPassword;
    }

    public String getTerminalId() {
        return terminalId;
    }

    public String getMerchantId() {
        return merchantId;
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

    public String getRefundUsername() {
        return refundUsername;
    }

    public String getRefundPassword() {
        return refundPassword;
    }

    /**
     * GarantiPosAccount builder.
     *
     * @see GarantiPosAccount
     */
    public static class Builder {
        private Enums.Language language = Enums.Language.TR;
        private String terminalId;
        private String merchantId;
        private String storeKey;
        private String username;
        private String password;
        private String refundUsername;
        private String refundPassword;

        public Builder language(Enums.Language language) {
            this.language = language;
            return this;
        }

        public Builder terminalId(String terminalId) {
            this.terminalId = terminalId;
            return this;
        }

        public Builder merchantId(String merchantId) {
            this.merchantId = merchantId;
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

        public Builder refundUsername(String refundUsername) {
            this.refundUsername = refundUsername;
            return this;
        }

        public Builder refundPassword(String refundPassword) {
            this.refundPassword = refundPassword;
            return this;
        }

        /**
         * Build GarantiPosAccount.
         *
         * @return GarantiPosAccount
         * @throws MissingParameterException if required parameters are missing
         */
        public GarantiPosAccount build() {
            if (terminalId == null) throw new MissingParameterException("Terminal ID is required.");
            if (merchantId == null) throw new MissingParameterException("Merchant ID is required.");
            if (storeKey == null) throw new MissingParameterException("Store key is required.");
            if (username == null) throw new MissingParameterException("Username is required.");
            if (password == null) throw new MissingParameterException("Password is required.");
            return new GarantiPosAccount(language, terminalId, merchantId, storeKey,
                    username, password,
                    refundUsername != null ? refundUsername : username,
                    refundPassword != null ? refundPassword : password);
        }
    }
}
