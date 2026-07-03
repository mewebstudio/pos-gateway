package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * AkbankPosAccount.
 *
 * <p>Account credentials for the Akbank new-generation JSON API payment gateway.</p>
 * <p>Note: This is separate from the legacy Akbank EstPos credentials.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseAccount
 */
public class AkbankPosAccount extends AbstractBaseAccount {
    private final String merchantSafeId;

    private final String terminalSafeId;

    private final String secretKey;

    private final String subMerchantId;

    public AkbankPosAccount(Enums.Language language, String merchantSafeId, String terminalSafeId,
                            String secretKey, String subMerchantId) {
        super(language);
        this.merchantSafeId = merchantSafeId;
        this.terminalSafeId = terminalSafeId;
        this.secretKey = secretKey;
        this.subMerchantId = subMerchantId;
    }

    public String getMerchantSafeId() {
        return merchantSafeId;
    }

    public String getTerminalSafeId() {
        return terminalSafeId;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public String getSubMerchantId() {
        return subMerchantId;
    }

    /**
     * AkbankPosAccount builder.
     *
     * @see AkbankPosAccount
     */
    public static class Builder {
        private Enums.Language language = Enums.Language.TR;
        private String merchantSafeId;
        private String terminalSafeId;
        private String secretKey;
        private String subMerchantId;

        public Builder language(Enums.Language language) {
            this.language = language;
            return this;
        }

        public Builder merchantSafeId(String merchantSafeId) {
            this.merchantSafeId = merchantSafeId;
            return this;
        }

        public Builder terminalSafeId(String terminalSafeId) {
            this.terminalSafeId = terminalSafeId;
            return this;
        }

        public Builder secretKey(String secretKey) {
            this.secretKey = secretKey;
            return this;
        }

        public Builder subMerchantId(String subMerchantId) {
            this.subMerchantId = subMerchantId;
            return this;
        }

        /**
         * Build AkbankPosAccount.
         *
         * @return AkbankPosAccount
         * @throws MissingParameterException if required parameters are missing
         */
        public AkbankPosAccount build() {
            if (merchantSafeId == null) throw new MissingParameterException("Merchant Safe ID is required.");
            if (terminalSafeId == null) throw new MissingParameterException("Terminal Safe ID is required.");
            if (secretKey == null) throw new MissingParameterException("Secret key is required.");
            return new AkbankPosAccount(language, merchantSafeId, terminalSafeId, secretKey, subMerchantId);
        }
    }
}
