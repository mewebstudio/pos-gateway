package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.model.account.EstPosAccount;
import com.mewebstudio.pos.model.account.IAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mewebstudio.pos.exception.NotImplementedException;

import java.util.Arrays;
import java.util.Map;

/**
 * EstPosCrypt.
 *
 * <p>Hash implementation for the Payten (Asseco) EST POS gateway.</p>
 * <p>Uses SHA-1 with Base64 encoding.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class EstPosCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(EstPosCrypt.class);

    /**
     * {@inheritDoc}
     *
     * <p>Hash order: clientId | orderId | amount | currency | successUrl | failUrl |
     * txType | installment | random | storeKey</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        EstPosAccount estAccount = cast(account);
        String input = String.join(HASH_SEPARATOR, Arrays.asList(
                estAccount.getClientId(),
                formInputs.getOrDefault("orderId", ""),
                formInputs.getOrDefault("amount", ""),
                formInputs.getOrDefault("currency", ""),
                formInputs.getOrDefault("successUrl", ""),
                formInputs.getOrDefault("failUrl", ""),
                formInputs.getOrDefault("txType", ""),
                formInputs.getOrDefault("installment", ""),
                formInputs.getOrDefault("random", ""),
                estAccount.getStoreKey()
        ));
        return hashString(input, null);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Reconstructs the hash from HASHPARAMS field in callback data and compares.</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        EstPosAccount estAccount = cast(account);
        if (estAccount.getStoreKey() == null) {
            throw new MissingParameterException("Store key is missing!");
        }
        String actual = hashFromParams(estAccount.getStoreKey(), callbackData, "HASHPARAMS", ":");
        String expected = callbackData.getOrDefault("HASH", callbackData.getOrDefault("hash", ""));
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
     * <p>Not used for EST POS non-3D payments.</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        throw new NotImplementedException("createHash is not used for EstPos.");
    }

    /**
     * Casts IAccount to EstPosAccount, throwing an exception if the type is incorrect.
     *
     * @param account the IAccount instance to cast
     * @return the cast EstPosAccount instance
     * @throws IllegalArgumentException if the account is not an instance of EstPosAccount
     */
    private EstPosAccount cast(IAccount account) {
        if (!(account instanceof EstPosAccount)) {
            throw new IllegalArgumentException("Expected EstPosAccount but got: " + account.getClass().getName());
        }
        return (EstPosAccount) account;
    }
}
