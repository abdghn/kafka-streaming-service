package com.example.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TransactionDTO {

    @JsonProperty("transaction_id")
    public String transactionId;

    @JsonProperty("user_id")
    public String userId;

    @JsonProperty("amount")
    public BigDecimal amount;

    @JsonProperty("currency")
    public String currency = "IDR";

    @JsonProperty("merchant")
    public String merchant;

    @JsonProperty("description")
    public String description;

    @JsonProperty("transaction_time")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    public LocalDateTime transactionTime;

    // Default constructor
    public TransactionDTO() {}

    // Constructor
    public TransactionDTO(String transactionId, String userId, BigDecimal amount,
                          String currency, String merchant, String description,
                          LocalDateTime transactionTime) {
        this.transactionId = transactionId;
        this.userId = userId;
        this.amount = amount;
        this.currency = currency;
        this.merchant = merchant;
        this.description = description;
        this.transactionTime = transactionTime;
    }

    @Override
    public String toString() {
        return "TransactionDTO{" +
                "transactionId='" + transactionId + '\'' +
                ", userId='" + userId + '\'' +
                ", amount=" + amount +
                ", currency='" + currency + '\'' +
                ", merchant='" + merchant + '\'' +
                ", transactionTime=" + transactionTime +
                '}';
    }
}

// Processed Transaction DTO
class ProcessedTransactionDTO {

    @JsonProperty("transaction_id")
    public String transactionId;

    @JsonProperty("user_id")
    public String userId;

    @JsonProperty("amount")
    public BigDecimal amount;

    @JsonProperty("currency")
    public String currency;

    @JsonProperty("merchant")
    public String merchant;

    @JsonProperty("description")
    public String description;

    @JsonProperty("transaction_time")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    public LocalDateTime transactionTime;

    @JsonProperty("processed_time")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    public LocalDateTime processedTime;

    @JsonProperty("status")
    public String status;

    @JsonProperty("risk_level")
    public String riskLevel;

    @JsonProperty("daily_total")
    public BigDecimal dailyTotal;

    @JsonProperty("transaction_count_today")
    public long transactionCountToday;

    @JsonProperty("processing_notes")
    public String processingNotes;

    // Default constructor
    public ProcessedTransactionDTO() {}

    // Constructor
    public ProcessedTransactionDTO(String transactionId, String userId, BigDecimal amount,
                                   String currency, String merchant, String description,
                                   LocalDateTime transactionTime, LocalDateTime processedTime,
                                   String status, String riskLevel, BigDecimal dailyTotal,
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

// Alert DTO
class TransactionAlertDTO {

    @JsonProperty("alert_id")
    public String alertId;

    @JsonProperty("transaction_id")
    public String transactionId;

    @JsonProperty("user_id")
    public String userId;

    @JsonProperty("alert_type")
    public String alertType;

    @JsonProperty("alert_message")
    public String alertMessage;

    @JsonProperty("amount")
    public BigDecimal amount;

    @JsonProperty("risk_level")
    public String riskLevel;

    @JsonProperty("created_time")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    public LocalDateTime createdTime;

    @JsonProperty("metadata")
    public AlertMetadata metadata;

    // Default constructor
    public TransactionAlertDTO() {}

    // Constructor
    public TransactionAlertDTO(String alertId, String transactionId, String userId,
                               String alertType, String alertMessage, BigDecimal amount,
                               String riskLevel, LocalDateTime createdTime, AlertMetadata metadata) {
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

    // Inner class for alert metadata
    public static class AlertMetadata {
        @JsonProperty("daily_total")
        public BigDecimal dailyTotal;

        @JsonProperty("transaction_count")
        public long transactionCount;

        @JsonProperty("threshold_exceeded")
        public boolean thresholdExceeded;

        public AlertMetadata() {}

        public AlertMetadata(BigDecimal dailyTotal, long transactionCount, boolean thresholdExceeded) {
            this.dailyTotal = dailyTotal;
            this.transactionCount = transactionCount;
            this.thresholdExceeded = thresholdExceeded;
        }
    }
}