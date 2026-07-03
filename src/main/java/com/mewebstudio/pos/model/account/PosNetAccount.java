package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * PosNetAccount.
 *
 * <p>Account class for the PosNet payment gateway (Yapı Kredi Bank).</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseAccount
 */
public class PosNetAccount extends AbstractBaseAccount {
    private final String merchantId;

    private final String terminalId;

    private final String posNetId;

    private final String storeKey;

    public PosNetAccount(Enums.Language language, String merchantId, String terminalId,
                         String posNetId, String storeKey) {
        super(language);
        this.merchantId = merchantId;
        this.terminalId = terminalId;
        this.posNetId = posNetId;
        this.storeKey = storeKey;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public String getTerminalId() {
        return terminalId;
    }

    public String getPosNetId() {
        return posNetId;
    }

    public String getStoreKey() {
        return storeKey;
    }

    /**
     * PosNetAccount builder.
     *
     * @see PosNetAccount
     */
    public static class Builder {
        private Enums.Language language = Enums.Language.TR;
        private String merchantId;
        private String terminalId;
        private String posNetId;
        private String storeKey;

        public Builder language(Enums.Language language) {
            this.language = language;
            return this;
        }

        public Builder merchantId(String merchantId) {
            this.merchantId = merchantId;
            return this;
        }

        public Builder terminalId(String terminalId) {
            this.terminalId = terminalId;
            return this;
        }

        public Builder posNetId(String posNetId) {
            this.posNetId = posNetId;
            return this;
        }

        public Builder storeKey(String storeKey) {
            this.storeKey = storeKey;
            return this;
        }

        /**
         * Build PosNetAccount.
         *
         * @return PosNetAccount
         * @throws MissingParameterException if required parameters are missing
         */
        public PosNetAccount build() {
            if (merchantId == null) throw new MissingParameterException("Merchant ID is required.");

            if (terminalId == null) throw new MissingParameterException("Terminal ID is required.");

            if (posNetId == null) throw new MissingParameterException("PosNet ID is required.");

            if (storeKey == null) throw new MissingParameterException("Store key is required.");

            return new PosNetAccount(language, merchantId, terminalId, posNetId, storeKey);
        }
    }
}
