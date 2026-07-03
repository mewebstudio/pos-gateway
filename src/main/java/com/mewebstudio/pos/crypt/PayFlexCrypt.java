package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.PayFlexAccount;
import com.mewebstudio.pos.exception.NotImplementedException;

import java.util.Arrays;
import java.util.Map;

/**
 * PayFlexCrypt.
 *
 * <p>Hash implementation for VakıfBank PayFlex gateways (both V4 and Common Payment V4).</p>
 * <p>Uses SHA-1 with Base64 encoding and empty string separator.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class PayFlexCrypt extends AbstractBaseCrypt implements ICrypt {
    /**
     * {@inheritDoc}
     *
     * <p>Not used for PayFlex 3D form — the bank uses an enrollment check flow.</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        throw new NotImplementedException("PayFlex uses enrollment check, not a static 3D hash.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Not used for PayFlex callback verification.</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        throw new NotImplementedException("PayFlex does not use a separate 3D hash check.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Hash order for PayFlexCPV4: HostMerchantId | AmountCode | Amount | MerchantPassword | (empty) | VBank3DPay2014</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        PayFlexAccount pfAccount = cast(account);
        String input = String.join("", Arrays.asList(
                String.valueOf(requestData.getOrDefault("HostMerchantId", pfAccount.getMerchantId())),
                String.valueOf(requestData.getOrDefault("AmountCode", "")),
                String.valueOf(requestData.getOrDefault("Amount", "")),
                pfAccount.getPassword(),
                "",
                "VBank3DPay2014"
        ));
        return hashString(input, null);
    }

    /**
     * Casts the generic IAccount to PayFlexAccount, throwing an exception if the type is incorrect.
     *
     * @param account the IAccount instance to cast
     * @return the cast PayFlexAccount instance
     * @throws IllegalArgumentException if the account is not an instance of PayFlexAccount
     */
    private PayFlexAccount cast(IAccount account) {
        if (!(account instanceof PayFlexAccount)) {
            throw new IllegalArgumentException("Expected PayFlexAccount but got: " + account.getClass().getName());
        }
        return (PayFlexAccount) account;
    }
}
