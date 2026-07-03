package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.PayForAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mewebstudio.pos.exception.NotImplementedException;

import java.util.Arrays;
import java.util.Map;

/**
 * PayForPosCrypt.
 *
 * <p>Hash implementation for the PayFor (Finansbank / Ziraat Katılım) payment gateway.</p>
 * <p>Uses SHA-1 with Base64 encoding and empty string separator.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class PayForPosCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(PayForPosCrypt.class);

    /**
     * {@inheritDoc}
     *
     * <p>Hash order: MbrId | OrderId | PurchAmount | OkUrl | FailUrl | TxnType | InstallmentCount | Rnd | storeKey</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        PayForAccount pfAccount = cast(account);
        String input = String.join("", Arrays.asList(
                formInputs.getOrDefault("MbrId", ""),
                formInputs.getOrDefault("OrderId", ""),
                formInputs.getOrDefault("PurchAmount", ""),
                formInputs.getOrDefault("OkUrl", ""),
                formInputs.getOrDefault("FailUrl", ""),
                formInputs.getOrDefault("TxnType", ""),
                formInputs.getOrDefault("InstallmentCount", ""),
                formInputs.getOrDefault("Rnd", ""),
                pfAccount.getStoreKey()
        ));
        return hashString(input, null);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Hash order (response): clientId | storeKey | OrderId | AuthCode | ProcReturnCode | 3DStatus | ResponseRnd | username</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        PayForAccount pfAccount = cast(account);
        String input = String.join("", Arrays.asList(
                pfAccount.getMerchantId(),
                pfAccount.getStoreKey(),
                callbackData.getOrDefault("OrderId", ""),
                callbackData.getOrDefault("AuthCode", ""),
                callbackData.getOrDefault("ProcReturnCode", ""),
                callbackData.getOrDefault("3DStatus", ""),
                callbackData.getOrDefault("ResponseRnd", ""),
                pfAccount.getUsername()
        ));
        String actual = hashString(input, null);
        String expected = callbackData.getOrDefault("ResponseHash", "");
        if (expected.equals(actual)) {
            logger.debug("3D hash check passed.");
            return true;
        }
        logger.error("3D hash check failed. expected={}, actual={}", expected, actual);
        return false;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Not used for PayFor API requests.</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        throw new NotImplementedException("createHash is not used for PayForPos.");
    }

    /**
     * Casts IAccount to PayForAccount, throwing an exception if the type is incorrect.
     *
     * @param account the IAccount instance to cast
     * @return the cast PayForAccount instance
     * @throws IllegalArgumentException if the account is not an instance of PayForAccount
     */
    private PayForAccount cast(IAccount account) {
        if (!(account instanceof PayForAccount)) {
            throw new IllegalArgumentException("Expected PayForAccount but got: " + account.getClass().getName());
        }
        return (PayForAccount) account;
    }
}
