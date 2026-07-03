package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.IAccount;
import com.mewebstudio.pos.model.account.PayFlexAccount;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * PayFlexCPV4PosRequestDataMapper.
 *
 * <p>Builds VakıfBank PayFlex CP V4 request structures.</p>
 *
 * <p>This variant only supports 3D enrollment check, 3D form data generation, and
 * custom queries. All other operations throw {@link UnsupportedOperationException}.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class PayFlexCPV4PosRequestDataMapper extends AbstractRequestDataMapper {
    /**
     * Constructs the mapper with transaction type and currency mappings.
     *
     * @param crypt hash implementation
     */
    public PayFlexCPV4PosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "Sale");
        txTypeMappings.put(Enums.TransactionType.PAY_PRE_AUTH, "Auth");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "Cancel");
        txTypeMappings.put(Enums.TransactionType.REFUND, "Refund");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "Refund");
    }

    /**
     * {@inheritDoc}
     *
     * <p>Builds the 3D enrollment check and form redirect data for PayFlex CP V4.
     * The enrollment check data is embedded as form inputs.</p>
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
        PayFlexAccount payFlex = cast(account);

        Map<String, String> enrollmentInputs = buildEnrollmentCheckData(payFlex, order, txType, card);
        enrollmentInputs.put("hash", crypt.create3DHash(account, enrollmentInputs));
        return new ThreeDFormData(gatewayUrl, enrollmentInputs);
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4Pos does not support 3D provision
     */
    @Override
    public Map<String, Object> create3DPaymentRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType txType,
            Map<String, String> callbackData
    ) {
        throw new UnsupportedOperationException("create3DPaymentRequestData is not supported for PayFlexCPV4Pos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4Pos does not support non-secure payments
     */
    @Override
    public Map<String, Object> createNonSecurePaymentRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType txType,
            Card card
    ) {
        throw new UnsupportedOperationException("createNonSecurePaymentRequestData is not supported for PayFlexCPV4Pos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4Pos does not support post-auth
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createNonSecurePostAuthPaymentRequestData is not supported for PayFlexCPV4Pos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4Pos does not support status queries
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createStatusRequestData is not supported for PayFlexCPV4Pos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4Pos does not support cancel
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createCancelRequestData is not supported for PayFlexCPV4Pos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4Pos does not support refunds
     */
    @Override
    public Map<String, Object> createRefundRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType refundTxType
    ) {
        throw new UnsupportedOperationException("createRefundRequestData is not supported for PayFlexCPV4Pos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4Pos does not support history queries
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        throw new UnsupportedOperationException("createHistoryRequestData is not supported for PayFlexCPV4Pos.");
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException PayFlexCPV4Pos does not support order history queries
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        throw new UnsupportedOperationException("createOrderHistoryRequestData is not supported for PayFlexCPV4Pos.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        PayFlexAccount payFlex = cast(account);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("MerchantId", payFlex.getMerchantId());
        data.put("Password", payFlex.getPassword());
        data.put("TerminalNo", payFlex.getTerminalId());
        data.putAll(requestData);
        return data;
    }

    /**
     * Overrides base: single payment maps to {@code "0"}.
     *
     * @param installment installment count
     * @return installment string
     */
    @Override
    protected String mapInstallment(int installment) {
        return installment > 1 ? String.valueOf(installment) : "0";
    }

    /**
     * Builds the enrollment check form data for the 3D CP payment flow.
     *
     * @param account PayFlex account
     * @param order   order
     * @param txType  transaction type
     * @param card    credit card (nullable for 3D host model)
     * @return enrollment check form fields
     */
    private Map<String, String> buildEnrollmentCheckData(
            PayFlexAccount account,
            Order order,
            Enums.TransactionType txType,
            Card card
    ) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("MerchantId", account.getMerchantId());
        data.put("MerchantType", String.valueOf(account.getMerchantType()));
        data.put("PurchaseAmount", String.format("%.2f", order.getAmount()));
        data.put("VerifyEnrollmentRequestId", order.getId());
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("SuccessUrl", order.getSuccessUrl());
        data.put("FailureUrl", order.getFailUrl());
        data.put("SessionInfo", order.getId());
        data.put("InstallmentCount", mapInstallment(order.getInstallment()));
        data.put("TransactionType", mapTxType(txType));

        if (card != null) {
            data.put("BrandNumber", mapCardProvider(card.getProvider()));
            data.put("CVV", card.getCvv());
            data.put("PAN", card.getNumber());
            data.put("ExpireMonth", card.getExpiryMonth());
            data.put("ExpireYear", card.getExpiryYear());
            data.put("CardHoldersName", card.getHolderName() != null ? card.getHolderName() : "");
        }

        if (account.getSubMerchantId() != null) {
            data.put("SubMerchantId", account.getSubMerchantId());
        }
        return data;
    }

    /**
     * Casts {@link IAccount} to {@link PayFlexAccount}.
     *
     * @param account account to cast
     * @return PayFlexAccount
     * @throws IllegalArgumentException if account is not a PayFlexAccount
     */
    private PayFlexAccount cast(IAccount account) {
        if (!(account instanceof PayFlexAccount)) {
            throw new IllegalArgumentException("PayFlexCPV4PosRequestDataMapper requires a PayFlexAccount.");
        }
        return (PayFlexAccount) account;
    }

    /**
     * Maps the card provider enum to the corresponding PayFlex brand number.
     *
     * @param provider card provider enum
     * @return brand number as string, or empty string if provider is null
     */
    private String mapCardProvider(Enums.CardProvider provider) {
        if (provider == null) {
            return "";
        }
        return switch (provider) {
            case VISA -> "100";
            case MASTERCARD -> "200";
            case TROY -> "300";
            case AMERICAN_EXPRESS -> "400";
        };
    }
}
