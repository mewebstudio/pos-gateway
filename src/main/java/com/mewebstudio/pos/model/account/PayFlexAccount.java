package com.mewebstudio.pos.model.account;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.exception.MissingParameterException;

/**
 * PayFlexAccount.
 *
 * <p>Account credentials for VakıfBank PayFlex (INNOVA) payment gateways.</p>
 * <p>Used by both PayFlexV4Pos (VPOS 7/24) and PayFlexCPV4Pos (Common Payment V4).</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseAccount
 */
public class PayFlexAccount extends AbstractBaseAccount {
    /**
     * Standard merchant (no sub-branch).
     */
    public static final int MERCHANT_TYPE_STANDARD = 0;

    /**
     * Sub-dealer (requires subMerchantId).
     */
    public static final int MERCHANT_TYPE_SUB_DEALER = 2;

    private final String merchantId;

    private final String password;

    private final String terminalId;

    private final int merchantType;

    private final String subMerchantId;

    public PayFlexAccount(Enums.Language language, String merchantId, String password,
                          String terminalId, int merchantType, String subMerchantId) {
        super(language);
        this.merchantId = merchantId;
        this.password = password;
        this.terminalId = terminalId;
        this.merchantType = merchantType;
        this.subMerchantId = subMerchantId;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public String getPassword() {
        return password;
    }

    public String getTerminalId() {
        return terminalId;
    }

    public int getMerchantType() {
        return merchantType;
    }

    public String getSubMerchantId() {
        return subMerchantId;
    }

    public boolean isSubBranch() {
        return merchantType == MERCHANT_TYPE_SUB_DEALER;
    }

    /**
     * PayFlexAccount builder.
     *
     * @see PayFlexAccount
     */
    public static class Builder {
        private Enums.Language language = Enums.Language.TR;
        private String merchantId;
        private String password;
        private String terminalId;
        private int merchantType = MERCHANT_TYPE_STANDARD;
        private String subMerchantId;

        public Builder language(Enums.Language language) {
            this.language = language;
            return this;
        }

        public Builder merchantId(String merchantId) {
            this.merchantId = merchantId;
            return this;
        }

        public Builder password(String password) {
            this.password = password;
            return this;
        }

        public Builder terminalId(String terminalId) {
            this.terminalId = terminalId;
            return this;
        }

        public Builder merchantType(int merchantType) {
            this.merchantType = merchantType;
            return this;
        }

        public Builder subMerchantId(String subMerchantId) {
            this.subMerchantId = subMerchantId;
            return this;
        }

        /**
         * Build PayFlexAccount.
         *
         * @return PayFlexAccount
         * @throws MissingParameterException if required parameters are missing
         */
        public PayFlexAccount build() {
            if (merchantId == null) throw new MissingParameterException("Merchant ID is required.");
            if (password == null) throw new MissingParameterException("Password is required.");
            if (terminalId == null) throw new MissingParameterException("Terminal ID is required.");
            if (merchantType == MERCHANT_TYPE_SUB_DEALER && subMerchantId == null) {
                throw new MissingParameterException("Sub-merchant ID is required for SUB_DEALER merchant type.");
            }
            return new PayFlexAccount(language, merchantId, password, terminalId, merchantType, subMerchantId);
        }
    }
}
