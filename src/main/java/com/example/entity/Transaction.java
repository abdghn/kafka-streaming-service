package com.example.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "transactions")
public class Transaction extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "transaction_id", unique = true, nullable = false)
    public String transactionId;


    @Column(name = "user_id", nullable = false)
    public String userId;


    @Column(name = "amount", precision = 15, scale = 2, nullable = false)
    public BigDecimal amount;

    @Column(name = "currency", nullable = false)
    public String currency = "IDR";


    @Column(name = "merchant", nullable = false)
    public String merchant;


    @Column(name = "description")
    public String description;


    @Column(name = "transaction_time", nullable = false)
    public LocalDateTime transactionTime;

    @Column(name = "processed_time")
    public LocalDateTime processedTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    public TransactionStatus status = TransactionStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level")
    public RiskLevel riskLevel = RiskLevel.LOW;

    @Column(name = "is_fraud_alert")
    public Boolean isFraudAlert = false;


    @Column(name = "processing_notes")
    public String processingNotes;

    // Default constructor
    public Transaction() {}

    // Constructor for creating from incoming data
    public Transaction(String transactionId, String userId, BigDecimal amount,
                       String currency, String merchant, String description,
                       LocalDateTime transactionTime) {
        this.transactionId = transactionId;
        this.userId = userId;
        this.amount = amount;
        this.currency = currency;
        this.merchant = merchant;
        this.description = description;
        this.transactionTime = transactionTime;
        this.processedTime = LocalDateTime.now();
    }

    public enum TransactionStatus {
        PENDING, PROCESSED, FAILED, FRAUD_DETECTED
    }

    public enum RiskLevel {
        LOW, MEDIUM, HIGH, CRITICAL
    }

    // Custom queries
    public static long countByUserIdAndDate(String userId, LocalDateTime startDate, LocalDateTime endDate) {
        return count("userId = ?1 AND transactionTime >= ?2 AND transactionTime < ?3",
                userId, startDate, endDate);
    }

    public static BigDecimal sumAmountByUserIdAndDate(String userId, LocalDateTime startDate, LocalDateTime endDate) {
        return find("SELECT COALESCE(SUM(amount), 0) FROM Transaction " +
                        "WHERE userId = ?1 AND transactionTime >= ?2 AND transactionTime < ?3",
                userId, startDate, endDate).project(BigDecimal.class).firstResult();
    }

    @Override
    public String toString() {
        return "Transaction{" +
                "id=" + id +
                ", transactionId='" + transactionId + '\'' +
                ", userId='" + userId + '\'' +
                ", amount=" + amount +
                ", currency='" + currency + '\'' +
                ", merchant='" + merchant + '\'' +
                ", transactionTime=" + transactionTime +
                ", status=" + status +
                ", riskLevel=" + riskLevel +
                '}';
    }
}