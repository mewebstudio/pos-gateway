package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * InterPosAccount.
 *
 * <p>Account credentials for the InterPos (Denizbank) payment gateway.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseAccount
 */
public class InterPosAccount extends AbstractBaseAccount {
    private final String shopCode;

    private final String username;

    private final String password;

    private final String storeKey;

    public InterPosAccount(Enums.Language language, String shopCode, String username,
                           String password, String storeKey) {
        super(language);
        this.shopCode = shopCode;
        this.username = username;
        this.password = password;
        this.storeKey = storeKey;
    }

    public String getShopCode() {
        return shopCode;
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

    /**
     * InterPosAccount builder.
     *
     * @see InterPosAccount
     */
    public static class Builder {
        private Enums.Language language = Enums.Language.TR;
        private String shopCode;
        private String username;
        private String password;
        private String storeKey;

        public Builder language(Enums.Language language) {
            this.language = language;
            return this;
        }

        public Builder shopCode(String shopCode) {
            this.shopCode = shopCode;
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

        /**
         * Build InterPosAccount.
         *
         * @return InterPosAccount
         * @throws MissingParameterException if required parameters are missing
         */
        public InterPosAccount build() {
            if (shopCode == null) throw new MissingParameterException("Shop code is required.");
            if (username == null) throw new MissingParameterException("Username is required.");
            if (password == null) throw new MissingParameterException("Password is required.");
            if (storeKey == null) throw new MissingParameterException("Store key is required.");
            return new InterPosAccount(language, shopCode, username, password, storeKey);
        }
    }
}
