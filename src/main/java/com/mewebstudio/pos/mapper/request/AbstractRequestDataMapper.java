package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AbstractRequestDataMapper.
 *
 * <p>Base class for all request data mapper implementations. Provides:</p>
 * <ul>
 *   <li>Transaction type and payment model mappings</li>
 *   <li>Common amount/installment formatting helpers</li>
 *   <li>Shared crypt instance for hash generation</li>
 * </ul>
 *
 * <p>Subclasses populate {@link #txTypeMappings} and {@link #secureTypeMappings}.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see IRequestDataMapper
 */
public abstract class AbstractRequestDataMapper implements IRequestDataMapper {
    protected final Logger logger = LoggerFactory.getLogger(getClass());

    protected final ICrypt crypt;

    /**
     * Mapping from normalized {@link Enums.TransactionType} to the bank-specific API string.
     *
     * <p>Subclasses populate this in their constructors or static initializers.</p>
     */
    protected Map<Enums.TransactionType, String> txTypeMappings = new LinkedHashMap<>();

    /**
     * Mapping from normalized {@link Enums.PaymentModel} to the bank-specific secure type string.
     */
    protected Map<Enums.PaymentModel, String> secureTypeMappings = new LinkedHashMap<>();

    /**
     * Constructs the base mapper with the given crypt instance.
     *
     * @param crypt crypt implementation used for hash generation
     */
    protected AbstractRequestDataMapper(ICrypt crypt) {
        this.crypt = crypt;
    }

    /**
     * Maps a normalized transaction type to the bank-specific string value.
     *
     * @param txType normalized transaction type
     * @return bank-specific transaction type string
     * @throws UnsupportedOperationException if the transaction type has no mapping
     */
    protected String mapTxType(Enums.TransactionType txType) {
        String mapped = txTypeMappings.get(txType);
        if (mapped == null) {
            throw new UnsupportedOperationException("Unsupported transaction type: " + txType);
        }
        return mapped;
    }

    /**
     * Converts an installment count to the bank-specific string representation.
     *
     * <p>Default: returns the count as a string if &gt; 1, or {@code ""} otherwise.
     * Subclasses may override.</p>
     *
     * @param installment installment count
     * @return bank-specific installment string
     */
    protected String mapInstallment(int installment) {
        return installment > 1 ? String.valueOf(installment) : "";
    }

    /**
     * Formats a {@link BigDecimal} amount for inclusion in API requests.
     *
     * <p>Default: two decimal places (e.g., {@code "100.00"}).
     * Subclasses may override for bank-specific formats.</p>
     *
     * @param amount amount to format
     * @return formatted amount string
     */
    protected String formatAmount(BigDecimal amount) {
        return String.format("%.2f", amount);
    }

    /**
     * Returns the language string for the bank API based on the account language setting.
     *
     * @param account gateway account
     * @return language code string (e.g., {@code "tr"} or {@code "en"})
     */
    protected String getLang(IAccount account) {
        return account.getLanguage() == Enums.Language.EN ? "en" : "tr";
    }

    /**
     * {@inheritDoc}
     *
     * <p>Default: throws {@link UnsupportedOperationException}.
     * Gateways that support history queries must override.</p>
     *
     * @throws UnsupportedOperationException always
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        throw new UnsupportedOperationException("createHistoryRequestData is not implemented for this gateway.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Default: returns a copy of {@code requestData} with no modifications.
     * Subclasses that add account credentials or default fields should override.</p>
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        return new LinkedHashMap<>(requestData);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Default: throws {@link UnsupportedOperationException}.
     * Gateways that support 3D Pay model must override.</p>
     *
     * @throws UnsupportedOperationException always
     */
    @Override
    public ThreeDFormData create3DFormData(
            IAccount account,
            Order order,
            Enums.PaymentModel model,
            Enums.TransactionType txType,
            String gatewayUrl,
            Card card
    ) {
        throw new UnsupportedOperationException("create3DFormData is not implemented for this gateway.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Default: throws {@link UnsupportedOperationException}.
     * Gateways that support status queries must override.</p>
     *
     * @throws UnsupportedOperationException always
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createStatusRequestData is not implemented for this gateway.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Default: throws {@link UnsupportedOperationException}.
     * Gateways that support order history queries must override.</p>
     *
     * @throws UnsupportedOperationException always
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createOrderHistoryRequestData is not implemented for this gateway.");
    }
}
