package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.InterPosAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mewebstudio.pos.exception.NotImplementedException;

import java.util.Arrays;
import java.util.Map;

/**
 * InterPosCrypt.
 *
 * <p>Hash implementation for the InterPos (Denizbank) payment gateway.</p>
 * <p>Uses SHA-1 with Base64 encoding and empty string separator.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class InterPosCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(InterPosCrypt.class);

    /**
     * {@inheritDoc}
     *
     * <p>Hash order: ShopCode | OrderId | PurchAmount | OkUrl | FailUrl | TxnType | InstallmentCount | Rnd | storeKey</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        InterPosAccount iAccount = cast(account);
        String input = String.join("", Arrays.asList(
                formInputs.getOrDefault("ShopCode", ""),
                formInputs.getOrDefault("OrderId", ""),
                formInputs.getOrDefault("PurchAmount", ""),
                formInputs.getOrDefault("OkUrl", ""),
                formInputs.getOrDefault("FailUrl", ""),
                formInputs.getOrDefault("TxnType", ""),
                formInputs.getOrDefault("InstallmentCount", ""),
                formInputs.getOrDefault("Rnd", ""),
                iAccount.getStoreKey()
        ));
        return hashString(input, null);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Verifies using HASHPARAMS field with ':' separator.</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        InterPosAccount iAccount = cast(account);
        if (iAccount.getStoreKey() == null) {
            throw new MissingParameterException("Store key is missing!");
        }
        String actual = hashFromParams(iAccount.getStoreKey(), callbackData, "HASHPARAMS", ":");
        String expected = callbackData.getOrDefault("HASH", "");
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
     * <p>Not used for InterPos API requests.</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        throw new NotImplementedException("createHash is not used for InterPos.");
    }

    /**
     * Casts IAccount to InterPosAccount, throwing an exception if the type is incorrect.
     *
     * @param account the IAccount instance to cast
     * @return the cast InterPosAccount instance
     * @throws IllegalArgumentException if the account is not an instance of InterPosAccount
     */
    private InterPosAccount cast(IAccount account) {
        if (!(account instanceof InterPosAccount)) {
            throw new IllegalArgumentException("Expected InterPosAccount but got: " + account.getClass().getName());
        }
        return (InterPosAccount) account;
    }
}
