package com.mewebstudio.pos.mapper.request;

import com.mewebstudio.pos.Enums;
import com.mewebstudio.pos.crypt.ICrypt;
import com.mewebstudio.pos.model.Card;
import com.mewebstudio.pos.model.Order;
import com.mewebstudio.pos.model.ThreeDFormData;
import com.mewebstudio.pos.model.account.EstPosAccount;
import com.mewebstudio.pos.model.account.IAccount;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * EstPosRequestDataMapper.
 *
 * <p>Builds Payten (Asseco) EST POS XML API request structures.</p>
 *
 * <p>Shared by {@link com.mewebstudio.pos.gateway.EstPosGateway} and
 * {@link com.mewebstudio.pos.gateway.EstV3PosGateway}.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 * @see AbstractRequestDataMapper
 */
public class EstPosRequestDataMapper extends AbstractRequestDataMapper {
    /**
     * Constructs the mapper and populates TX type and secure type mappings.
     *
     * @param crypt hash implementation
     */
    public EstPosRequestDataMapper(ICrypt crypt) {
        super(crypt);

        txTypeMappings.put(Enums.TransactionType.PAY_AUTH, "Auth");
        txTypeMappings.put(Enums.TransactionType.PAY_PRE_AUTH, "PreAuth");
        txTypeMappings.put(Enums.TransactionType.PAY_POST_AUTH, "PostAuth");
        txTypeMappings.put(Enums.TransactionType.CANCEL, "Void");
        txTypeMappings.put(Enums.TransactionType.REFUND, "Credit");
        txTypeMappings.put(Enums.TransactionType.REFUND_PARTIAL, "Credit");
        txTypeMappings.put(Enums.TransactionType.STATUS, "ORDERSTATUS");
        txTypeMappings.put(Enums.TransactionType.ORDER_HISTORY, "ORDERHISTORY");

        secureTypeMappings.put(Enums.PaymentModel.THREE_D_SECURE, "3d");
        secureTypeMappings.put(Enums.PaymentModel.THREE_D_PAY, "3d_pay");
        secureTypeMappings.put(Enums.PaymentModel.THREE_D_PAY_HOSTING, "3d_pay_hosting");
        secureTypeMappings.put(Enums.PaymentModel.THREE_D_HOST, "3d_host");
        secureTypeMappings.put(Enums.PaymentModel.NON_SECURE, "regular");
    }

    /**
     * {@inheritDoc}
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
        EstPosAccount est = cast(account);
        String random = crypt.generateRandomString(128);
        String txTypeStr = mapTxType(txType);
        String installment = mapInstallment(order.getInstallment());
        String storeType = secureTypeMappings.getOrDefault(model, "3d");

        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("clientid", est.getClientId());
        inputs.put("storetype", storeType);
        inputs.put("amount", formatAmount(order.getAmount()));
        inputs.put("oid", order.getId());
        inputs.put("okUrl", order.getSuccessUrl());
        inputs.put("failUrl", order.getFailUrl());
        inputs.put("rnd", random);
        inputs.put("lang", getLang(account));
        inputs.put("currency", order.getCurrency().getNumericCode());
        inputs.put("taksit", installment);
        inputs.put("islemtipi", txTypeStr);

        if (card != null) {
            inputs.put("pan", card.getNumber());
            inputs.put("Ecom_Payment_Card_ExpDate_Month", card.getExpiryMonth());
            inputs.put("Ecom_Payment_Card_ExpDate_Year", card.getExpiryYear());
            inputs.put("cv2", card.getCvv());
        }

        inputs.put("hash", crypt.create3DHash(account, inputs));

        return new ThreeDFormData(gatewayUrl, inputs);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> create3DPaymentRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType txType,
            Map<String, String> callbackData
    ) {
        EstPosAccount est = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(est));
        data.put("Type", mapTxType(txType));
        data.put("IPAddress", order.getIp() != null ? order.getIp() : "");
        data.put("OrderId", order.getId());
        data.put("Total", formatAmount(order.getAmount()));
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("Taksit", mapInstallment(order.getInstallment()));
        data.put("Number", callbackData.getOrDefault("md", ""));
        data.put("PayerTxnId", callbackData.getOrDefault("xid", ""));
        data.put("PayerSecurityLevel", callbackData.getOrDefault("eci", ""));
        data.put("PayerAuthenticationCode", callbackData.getOrDefault("cavv", ""));
        data.put("Mode", "P");
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePaymentRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType txType,
            Card card
    ) {
        EstPosAccount est = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(est));
        data.put("Type", mapTxType(txType));
        data.put("IPAddress", order.getIp() != null ? order.getIp() : "");
        data.put("OrderId", order.getId());
        data.put("Total", formatAmount(order.getAmount()));
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("Taksit", mapInstallment(order.getInstallment()));
        data.put("Number", card.getNumber());
        data.put("Expires", card.getExpiryMonth() + "/" + card.getExpiryYear());
        data.put("Cvv2Val", card.getCvv());
        data.put("Mode", "P");
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createNonSecurePostAuthPaymentRequestData(IAccount account, Order order) {
        EstPosAccount est = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(est));
        data.put("Type", mapTxType(Enums.TransactionType.PAY_POST_AUTH));
        data.put("OrderId", order.getId());
        if (order.getAmount() != null && order.getAmount().compareTo(BigDecimal.ZERO) > 0) {
            data.put("Total", formatAmount(order.getAmount()));
        }
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCancelRequestData(IAccount account, Order order) {
        EstPosAccount est = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(est));
        data.put("OrderId", order.getId());
        data.put("Type", mapTxType(Enums.TransactionType.CANCEL));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createRefundRequestData(
            IAccount account,
            Order order,
            Enums.TransactionType refundTxType
    ) {
        EstPosAccount est = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(est));
        data.put("OrderId", order.getId());
        data.put("Currency", order.getCurrency().getNumericCode());
        data.put("Type", mapTxType(refundTxType));
        if (order.getAmount() != null) {
            data.put("Total", formatAmount(order.getAmount()));
        }
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createStatusRequestData(IAccount account, Order order) {
        EstPosAccount est = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(est));
        data.put("OrderId", order.getId());
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put(mapTxType(Enums.TransactionType.STATUS), "QUERY");
        data.put("Extra", extra);
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createOrderHistoryRequestData(IAccount account, Order order) {
        EstPosAccount est = cast(account);
        Map<String, Object> data = new LinkedHashMap<>(accountData(est));
        data.put("OrderId", order.getId());
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put(mapTxType(Enums.TransactionType.ORDER_HISTORY), "QUERY");
        data.put("Extra", extra);
        return data;
    }

    /**
     * {@inheritDoc}
     *
     * @throws UnsupportedOperationException EstPos does not support account-level history queries
     */
    @Override
    public Map<String, Object> createHistoryRequestData(IAccount account, Map<String, Object> data) {
        throw new UnsupportedOperationException("createHistoryRequestData is not supported for EstPos.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> createCustomQueryRequestData(IAccount account, Map<String, Object> requestData) {
        Map<String, Object> data = accountData(cast(account));
        data.putAll(requestData);
        return data;
    }

    /**
     * Builds the account credential fields shared by all API requests.
     *
     * @param account EstPos account
     * @return map with {@code Name}, {@code Password}, {@code ClientId}
     */
    private Map<String, Object> accountData(EstPosAccount account) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("Name", account.getUsername());
        data.put("Password", account.getPassword());
        data.put("ClientId", account.getClientId());
        return data;
    }

    /**
     * Casts {@link IAccount} to {@link EstPosAccount}.
     *
     * @param account account to cast
     * @return EstPosAccount
     * @throws IllegalArgumentException if account is not an EstPosAccount
     */
    private EstPosAccount cast(IAccount account) {
        if (!(account instanceof EstPosAccount)) {
            throw new IllegalArgumentException("EstPosRequestDataMapper requires an EstPosAccount.");
        }
        return (EstPosAccount) account;
    }
}
