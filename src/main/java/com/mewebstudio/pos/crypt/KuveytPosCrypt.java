package com.mewebstudio.pos.crypt;

import com.mewebstudio.pos.exception.MissingParameterException;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.KuveytPosAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mewebstudio.pos.exception.NotImplementedException;

import java.util.Arrays;
import java.util.Map;

/**
 * KuveytPosCrypt.
 *
 * <p>Hash implementation for Kuveyt Türk (and Vakıf Katılım) payment gateway.</p>
 * <p>Uses SHA-1 with Base64 encoding.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractBaseCrypt
 * @see ICrypt
 */
public class KuveytPosCrypt extends AbstractBaseCrypt implements ICrypt {
    private static final Logger logger = LoggerFactory.getLogger(KuveytPosCrypt.class);

    /**
     * {@inheritDoc}
     *
     * <p>Not used for Kuveyt POS 3D form.</p>
     */
    @Override
    public String create3DHash(IAccount account, Map<String, String> formInputs) {
        throw new NotImplementedException("create3DHash is not used for KuveytPos.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Not used for Kuveyt POS callback verification.</p>
     */
    @Override
    public boolean check3DHash(IAccount account, Map<String, String> callbackData) {
        throw new NotImplementedException("check3DHash is not used for KuveytPos.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Hash order: merchantId | orderId | amount | okUrl | failUrl | username | SHA1(storeKey)</p>
     */
    @Override
    public String createHash(IAccount account, Map<String, Object> requestData) {
        KuveytPosAccount kAccount = cast(account);
        if (kAccount.getStoreKey() == null) {
            throw new MissingParameterException("Store key is missing!");
        }
        String hashedPassword = hashString(kAccount.getStoreKey(), null);
        String input = String.join("", Arrays.asList(
                kAccount.getMerchantId(),
                String.valueOf(requestData.getOrDefault("orderId", "")),
                String.valueOf(requestData.getOrDefault("amount", "")),
                String.valueOf(requestData.getOrDefault("okUrl", "")),
                String.valueOf(requestData.getOrDefault("failUrl", "")),
                kAccount.getUsername(),
                hashedPassword
        ));
        return hashString(input, null);
    }

    /**
     * Casts IAccount to KuveytPosAccount, throwing an exception if the type is incorrect.
     *
     * @param account the IAccount instance to cast
     * @return the cast KuveytPosAccount instance
     * @throws IllegalArgumentException if the account is not an instance of KuveytPos
     */
    private KuveytPosAccount cast(IAccount account) {
        if (!(account instanceof KuveytPosAccount)) {
            logger.error("Expected KuveytPosAccount but got: {}", account.getClass().getName());
            throw new IllegalArgumentException("Expected KuveytPosAccount but got: " + account.getClass().getName());
        }
        return (KuveytPosAccount) account;
    }
}
