package com.example.messaging;

import com.example.dto.TransactionDTO;
import com.example.service.TransactionService;
import com.example.service.TransactionService.ProcessedTransaction;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.eclipse.microprofile.reactive.messaging.Message;
import org.jboss.logging.Logger;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

@ApplicationScoped
public class TransactionKafkaProcessor {

    private static final Logger LOG = Logger.getLogger(TransactionKafkaProcessor.class);

    private final ObjectMapper objectMapper;

    @Inject
    TransactionService transactionService;

    @Inject
    @Channel("processed-transactions")
    Emitter<String> processedTransactionEmitter;

    @Inject
    @Channel("transaction-alerts")
    Emitter<String> alertEmitter;

    public TransactionKafkaProcessor() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    /**
     * Memproses pesan yang masuk dari topic raw-transactions
     */
    @Incoming("raw-transactions")
    public CompletionStage<Void> processRawTransaction(Message<String> message) {
        return CompletableFuture
                .supplyAsync(() -> {
                    try {
                        String payload = message.getPayload();
                        LOG.infof("Received raw transaction: %s", payload);

                        // Parse JSON ke TransactionDTO
                        TransactionDTO transactionDTO = objectMapper.readValue(payload, TransactionDTO.class);
                        LOG.infof("Parsed transaction DTO: %s", transactionDTO);

                        // Proses transaksi melalui service
                        ProcessedTransaction processedTransaction = transactionService.processTransaction(transactionDTO);

                        // Kirim hasil processing ke topic processed-transactions
                        sendProcessedTransaction(processedTransaction);

                        // Jika ada fraud alert, kirim ke topic alerts
                        if (processedTransaction.isFraudAlert) {
                            sendFraudAlert(processedTransaction);
                        }

                        LOG.infof("Successfully processed transaction: %s", processedTransaction.transactionId);
                        return null;

                    } catch (Exception e) {
                        LOG.errorf("Error processing transaction message: %s", e.getMessage(), e);
                        // Dalam production, Anda mungkin ingin mengirim ke dead letter queue
                        throw new RuntimeException("Failed to process transaction", e);
                    }
                })
                .thenCompose(result -> message.ack())
                .exceptionally(throwable -> {
                    LOG.errorf("Failed to process message, sending NACK: %s", throwable.getMessage());
                    message.nack(throwable);
                    return null;
                });
    }

    /**
     * Mengirim processed transaction ke Kafka topic
     */
    private void sendProcessedTransaction(ProcessedTransaction processedTransaction) {
        try {
            ProcessedTransactionMessage message = new ProcessedTransactionMessage(
                    processedTransaction.transactionId,
                    processedTransaction.userId,
                    processedTransaction.amount,
                    processedTransaction.currency,
                    processedTransaction.merchant,
                    processedTransaction.description,
                    processedTransaction.transactionTime,
                    processedTransaction.processedTime,
                    processedTransaction.status,
                    processedTransaction.riskLevel,
                    processedTransaction.dailyTotal,
                    processedTransaction.transactionCount,
                    processedTransaction.processingNotes
            );

            String jsonMessage = objectMapper.writeValueAsString(message);

            processedTransactionEmitter.send(jsonMessage)
                    .whenComplete((success, failure) -> {
                        if (failure != null) {
                            LOG.errorf("Failed to send processed transaction: %s", failure.getMessage());
                        } else {
                            LOG.debugf("Sent processed transaction: %s", processedTransaction.transactionId);
                        }
                    });

        } catch (Exception e) {
            LOG.errorf("Error serializing processed transaction: %s", e.getMessage());
        }
    }

    /**
     * Mengirim fraud alert ke Kafka topic
     */
    private void sendFraudAlert(ProcessedTransaction processedTransaction) {
        try {
            FraudAlertMessage alertMessage = new FraudAlertMessage(
                    UUID.randomUUID().toString(),
                    processedTransaction.transactionId,
                    processedTransaction.userId,
                    "FRAUD_DETECTION",
                    generateAlertMessage(processedTransaction),
                    processedTransaction.amount,
                    processedTransaction.riskLevel,
                    LocalDateTime.now(),
                    new AlertMetadata(
                            processedTransaction.dailyTotal,
                            processedTransaction.transactionCount,
                            true
                    )
            );

            String jsonMessage = objectMapper.writeValueAsString(alertMessage);

            alertEmitter.send(jsonMessage)
                    .whenComplete((success, failure) -> {
                        if (failure != null) {
                            LOG.errorf("Failed to send fraud alert: %s", failure.getMessage());
                        } else {
                            LOG.infof("Sent fraud alert for transaction: %s", processedTransaction.transactionId);
                        }
                    });

        } catch (Exception e) {
            LOG.errorf("Error serializing fraud alert: %s", e.getMessage());
        }
    }

    private String generateAlertMessage(ProcessedTransaction transaction) {
        return String.format(
                "Fraud detected for transaction %s. Amount: %s %s. Risk Level: %s. Notes: %s",
                transaction.transactionId,
                transaction.amount,
                transaction.currency,
                transaction.riskLevel,
                transaction.processingNotes
        );
    }

    // Inner classes untuk message structure
    public static class ProcessedTransactionMessage {
        public String transactionId;
        public String userId;
        public java.math.BigDecimal amount;
        public String currency;
        public String merchant;
        public String description;
        public LocalDateTime transactionTime;
        public LocalDateTime processedTime;
        public String status;
        public String riskLevel;
        public java.math.BigDecimal dailyTotal;
        public long transactionCountToday;
        public String processingNotes;

        public ProcessedTransactionMessage() {}

        public ProcessedTransactionMessage(String transactionId, String userId, java.math.BigDecimal amount,
                                           String currency, String merchant, String description,
                                           LocalDateTime transactionTime, LocalDateTime processedTime,
                                           String status, String riskLevel, java.math.BigDecimal dailyTotal,
                                           long transactionCountToday, String processingNotes) {
            this.transactionId = transactionId;
            this.userId = userId;
            this.amount = amount;
            this.currency = currency;
            this.merchant = merchant;
            this.description = description;
            this.transactionTime = transactionTime;
            this.processedTime = processedTime;
            this.status = status;
            this.riskLevel = riskLevel;
            this.dailyTotal = dailyTotal;
            this.transactionCountToday = transactionCountToday;
            this.processingNotes = processingNotes;
        }
    }

    public static class FraudAlertMessage {
        public String alertId;
        public String transactionId;
        public String userId;
        public String alertType;
        public String alertMessage;
        public java.math.BigDecimal amount;
        public String riskLevel;
        public LocalDateTime createdTime;
        public AlertMetadata metadata;

        public FraudAlertMessage() {}

        public FraudAlertMessage(String alertId, String transactionId, String userId, String alertType,
                                 String alertMessage, java.math.BigDecimal amount, String riskLevel,
                                 LocalDateTime createdTime, AlertMetadata metadata) {
            this.alertId = alertId;
            this.transactionId = transactionId;
            this.userId = userId;
            this.alertType = alertType;
            this.alertMessage = alertMessage;
            this.amount = amount;
            this.riskLevel = riskLevel;
            this.createdTime = createdTime;
            this.metadata = metadata;
        }
    }

    public static class AlertMetadata {
        public java.math.BigDecimal dailyTotal;
        public long transactionCount;
        public boolean thresholdExceeded;

        public AlertMetadata() {}

        public AlertMetadata(java.math.BigDecimal dailyTotal, long transactionCount, boolean thresholdExceeded) {
            this.dailyTotal = dailyTotal;
            this.transactionCount = transactionCount;
            this.thresholdExceeded = thresholdExceeded;
        }
    }
}