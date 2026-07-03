package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.ParamPosAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * ParamPosCrypt.
 *
 * <p>Hash implementation for the Param payment gateway.</p>
 * <p>Uses SHA-1 with Base64 encoding.</p>
 *
 * <p>Hash order for 3D: secretKey + clientId + username + orderId + amount + okUrl + failUrl + txnType + installment + rnd</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class ParamPosCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(ParamPosCrypt.class);

    /**
     * {@inheritDoc}
     *
     * <p>Hash order: CLIENT_CODE + CLIENT_USERNAME + GUID + SIPARIS_ID + TUTAR + BASARILI_URL + HATA_URL + ISLEM_TIPI + TAKSIT + RND_SAY</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        ParamPosAccount pAccount = cast(account);
        String input = pAccount.getClientId()
                + pAccount.getUsername()
                + pAccount.getSecretKey()
                + formInputs.getOrDefault("SIPARIS_ID", "")
                + formInputs.getOrDefault("TUTAR", "")
                + formInputs.getOrDefault("BASARILI_URL", "")
                + formInputs.getOrDefault("HATA_URL", "")
                + formInputs.getOrDefault("ISLEM_TIPI", "")
                + formInputs.getOrDefault("TAKSIT", "")
                + formInputs.getOrDefault("RND_SAY", "");
        return hashString(input, null);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Verifies HASH field from callback using the same hash algorithm.</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        ParamPosAccount pAccount = cast(account);
        String input = pAccount.getClientId()
                + pAccount.getUsername()
                + pAccount.getSecretKey()
                + callbackData.getOrDefault("SIPARIS_ID", "")
                + callbackData.getOrDefault("TUTAR", "")
                + callbackData.getOrDefault("BASARILI_URL", "")
                + callbackData.getOrDefault("HATA_URL", "")
                + callbackData.getOrDefault("ISLEM_TIPI", "")
                + callbackData.getOrDefault("TAKSIT", "")
                + callbackData.getOrDefault("RND_SAY", "");
        String actual = hashString(input, null);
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
     * <p>Hash order for direct API: CLIENT_CODE + CLIENT_USERNAME + GUID + amount + orderId</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        ParamPosAccount pAccount = cast(account);
        String input = pAccount.getClientId()
                + pAccount.getUsername()
                + pAccount.getSecretKey()
                + requestData.getOrDefault("TUTAR", "")
                + requestData.getOrDefault("SIPARIS_ID", "");
        return hashString(input, null);
    }

    /**
     * Casts IAccount to ParamPosAccount, throwing an exception if the type is incorrect.
     *
     * @param account the IAccount instance to cast
     * @return the cast ParamPosAccount instance
     * @throws IllegalArgumentException if the account is not an instance of ParamPosAccount
     */
    private ParamPosAccount cast(IAccount account) {
        if (!(account instanceof ParamPosAccount)) {
            throw new IllegalArgumentException("Expected ParamPosAccount but got: " + account.getClass().getName());
        }
        return (ParamPosAccount) account;
    }
}
