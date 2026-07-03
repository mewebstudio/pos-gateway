package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * PayForAccount.
 *
 * <p>Account credentials for the PayFor payment gateway.</p>
 * <p>Used by Finansbank and Ziraat Katılım.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseAccount
 */
public class PayForAccount extends AbstractBaseAccount {
    public static final String MBR_ID_FINANSBANK = "5";

    private final String merchantId;

    private final String username;

    private final String password;

    private final String storeKey;

    private final String mbrId;

    public PayForAccount(Enums.Language language, String merchantId, String username,
                         String password, String storeKey, String mbrId) {
        super(language);
        this.merchantId = merchantId;
        this.username = username;
        this.password = password;
        this.storeKey = storeKey;
        this.mbrId = mbrId;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getStoreKey() {
        return storeKey;
    }

    public String getMbrId() {
        return mbrId;
    }

    /**
     * PayForAccount builder.
     *
     * @see PayForAccount
     */
    public static class Builder {
        private Enums.Language language = Enums.Language.TR;
        private String merchantId;
        private String username;
        private String password;
        private String storeKey;
        private String mbrId = MBR_ID_FINANSBANK;

        public Builder language(Enums.Language language) {
            this.language = language;
            return this;
        }

        public Builder merchantId(String merchantId) {
            this.merchantId = merchantId;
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

        public Builder storeKey(String storeKey) {
            this.storeKey = storeKey;
            return this;
        }

        public Builder mbrId(String mbrId) {
            this.mbrId = mbrId;
            return this;
        }

        /**
         * Build PayForAccount.
         *
         * @return PayForAccount
         * @throws MissingParameterException if required parameters are missing
         */
        public PayForAccount build() {
            if (merchantId == null) throw new MissingParameterException("Merchant ID is required.");
            if (username == null) throw new MissingParameterException("Username is required.");
            if (password == null) throw new MissingParameterException("Password is required.");
            if (storeKey == null) throw new MissingParameterException("Store key is required.");
            return new PayForAccount(language, merchantId, username, password, storeKey, mbrId);
        }
    }
}
