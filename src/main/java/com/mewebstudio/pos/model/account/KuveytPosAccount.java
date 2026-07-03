package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * KuveytPosAccount.
 *
 * <p>Account credentials for the Kuveyt Türk payment gateway.</p>
 * <p>Vakıf Katılım bank uses the same API.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseAccount
 */
public class KuveytPosAccount extends AbstractBaseAccount {
    private final String merchantId;

    private final String customerId;

    private final String username;

    private final String storeKey;

    private final String subMerchantId;

    public KuveytPosAccount(Enums.Language language, String merchantId, String customerId,
                            String username, String storeKey, String subMerchantId) {
        super(language);
        this.merchantId = merchantId;
        this.customerId = customerId;
        this.username = username;
        this.storeKey = storeKey;
        this.subMerchantId = subMerchantId;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getUsername() {
        return username;
    }

    public String getStoreKey() {
        return storeKey;
    }

    public String getSubMerchantId() {
        return subMerchantId;
    }

    /**
     * KuveytPosAccount builder.
     *
     * @see KuveytPosAccount
     */
    public static class Builder {
        private Enums.Language language = Enums.Language.TR;
        private String merchantId;
        private String customerId;
        private String username;
        private String storeKey;
        private String subMerchantId;

        public Builder language(Enums.Language language) {
            this.language = language;
            return this;
        }

        public Builder merchantId(String merchantId) {
            this.merchantId = merchantId;
            return this;
        }

        public Builder customerId(String customerId) {
            this.customerId = customerId;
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

        public Builder subMerchantId(String subMerchantId) {
            this.subMerchantId = subMerchantId;
            return this;
        }

        /**
         * Build KuveytPosAccount.
         *
         * @return KuveytPosAccount
         * @throws MissingParameterException if required parameters are missing
         */
        public KuveytPosAccount build() {
            if (merchantId == null) throw new MissingParameterException("Merchant ID is required.");
            if (customerId == null) throw new MissingParameterException("Customer ID is required.");
            if (username == null) throw new MissingParameterException("Username is required.");
            if (storeKey == null) throw new MissingParameterException("Store key is required.");
            return new KuveytPosAccount(language, merchantId, customerId, username, storeKey, subMerchantId);
        }
    }
}
