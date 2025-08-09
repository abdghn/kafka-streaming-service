package com.example.service;

import com.example.dto.TransactionDTO;
import com.example.entity.Transaction;
import com.example.entity.Transaction.RiskLevel;
import com.example.entity.Transaction.TransactionStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class TransactionService {

    private static final Logger LOG = Logger.getLogger(TransactionService.class);

    @ConfigProperty(name = "app.transaction.fraud-threshold", defaultValue = "10000")
    BigDecimal fraudThreshold;

    @ConfigProperty(name = "app.transaction.daily-limit", defaultValue = "50000")
    BigDecimal dailyLimit;

    /**
     * Memproses transaksi yang masuk dari Kafka
     */
    @Transactional
    public ProcessedTransaction processTransaction(TransactionDTO dto) {
        LOG.infof("Processing transaction: %s", dto.transactionId);

        try {
            // Validasi input
            validateTransaction(dto);

            // Cek apakah transaksi sudah ada
            Transaction existingTransaction = Transaction.find("transactionId", dto.transactionId).firstResult();
            if (existingTransaction != null) {
                LOG.warnf("Duplicate transaction detected: %s", dto.transactionId);
                return createProcessedTransaction(existingTransaction, "Duplicate transaction");
            }

            // Buat entity Transaction
            Transaction transaction = createTransactionEntity(dto);

            // Lakukan analisis risiko
            RiskAnalysis riskAnalysis = performRiskAnalysis(transaction);
            transaction.riskLevel = riskAnalysis.riskLevel;
            transaction.processingNotes = riskAnalysis.notes;

            // Set status berdasarkan hasil analisis
            if (riskAnalysis.isFraud) {
                transaction.status = TransactionStatus.FRAUD_DETECTED;
                transaction.isFraudAlert = true;
            } else {
                transaction.status = TransactionStatus.PROCESSED;
            }

            // Simpan ke database
            transaction.persist();

            LOG.infof("Transaction processed successfully: %s with risk level: %s",
                    transaction.transactionId, transaction.riskLevel);

            return createProcessedTransaction(transaction, riskAnalysis.notes);

        } catch (Exception e) {
            LOG.errorf("Error processing transaction %s: %s", dto.transactionId, e.getMessage());

            // Simpan sebagai failed transaction
            Transaction failedTransaction = createTransactionEntity(dto);
            failedTransaction.status = TransactionStatus.FAILED;
            failedTransaction.processingNotes = "Processing failed: " + e.getMessage();
            failedTransaction.persist();

            return createProcessedTransaction(failedTransaction, "Processing failed");
        }
    }

    private void validateTransaction(TransactionDTO dto) {
        if (dto.transactionId == null || dto.transactionId.trim().isEmpty()) {
            throw new IllegalArgumentException("Transaction ID cannot be empty");
        }
        if (dto.userId == null || dto.userId.trim().isEmpty()) {
            throw new IllegalArgumentException("User ID cannot be empty");
        }
        if (dto.amount == null || dto.amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
        if (dto.merchant == null || dto.merchant.trim().isEmpty()) {
            throw new IllegalArgumentException("Merchant cannot be empty");
        }
        if (dto.transactionTime == null) {
            throw new IllegalArgumentException("Transaction time cannot be null");
        }
    }

    private Transaction createTransactionEntity(TransactionDTO dto) {
        return new Transaction(
                dto.transactionId,
                dto.userId,
                dto.amount,
                dto.currency != null ? dto.currency : "IDR",
                dto.merchant,
                dto.description,
                dto.transactionTime
        );
    }

    private RiskAnalysis performRiskAnalysis(Transaction transaction) {
        RiskAnalysis analysis = new RiskAnalysis();
        StringBuilder notes = new StringBuilder();

        // 1. Cek threshold fraud untuk transaksi individual
        if (transaction.amount.compareTo(fraudThreshold) > 0) {
            analysis.riskLevel = RiskLevel.HIGH;
            analysis.isFraud = true;
            notes.append("High amount transaction. ");
        }

        // 2. Analisis transaksi harian user
        LocalDateTime startOfDay = transaction.transactionTime.toLocalDate().atStartOfDay();
        LocalDateTime endOfDay = startOfDay.plusDays(1);

        BigDecimal dailyTotal = Transaction.sumAmountByUserIdAndDate(
                transaction.userId, startOfDay, endOfDay
        );
        dailyTotal = dailyTotal.add(transaction.amount); // Include current transaction

        long dailyTransactionCount = Transaction.countByUserIdAndDate(
                transaction.userId, startOfDay, endOfDay
        ) + 1; // Include current transaction

        analysis.dailyTotal = dailyTotal;
        analysis.transactionCount = dailyTransactionCount;

        // 3. Cek daily limit
        if (dailyTotal.compareTo(dailyLimit) > 0) {
            analysis.riskLevel = RiskLevel.HIGH;
            analysis.isFraud = true;
            notes.append("Daily limit exceeded. ");
        }

        // 4. Cek frekuensi transaksi (lebih dari 10 transaksi per hari)
        if (dailyTransactionCount > 10) {
            if (analysis.riskLevel == RiskLevel.LOW) {
                analysis.riskLevel = RiskLevel.MEDIUM;
            }
            notes.append("High frequency transactions. ");
        }

        // 5. Cek waktu transaksi (tengah malam - dini hari)
        int hour = transaction.transactionTime.getHour();
        if (hour >= 0 && hour <= 5) {
            if (analysis.riskLevel == RiskLevel.LOW) {
                analysis.riskLevel = RiskLevel.MEDIUM;
            }
            notes.append("Late night transaction. ");
        }

        // 6. Set default jika tidak ada catatan khusus
        if (notes.length() == 0) {
            notes.append("Normal transaction. ");
        }

        analysis.notes = notes.toString().trim();
        return analysis;
    }

    private ProcessedTransaction createProcessedTransaction(Transaction transaction, String notes) {
        // Hitung ulang daily statistics untuk response
        LocalDateTime startOfDay = transaction.transactionTime.toLocalDate().atStartOfDay();
        LocalDateTime endOfDay = startOfDay.plusDays(1);

        BigDecimal dailyTotal = Transaction.sumAmountByUserIdAndDate(
                transaction.userId, startOfDay, endOfDay
        );
        long transactionCount = Transaction.countByUserIdAndDate(
                transaction.userId, startOfDay, endOfDay
        );

        return new ProcessedTransaction(
                transaction.transactionId,
                transaction.userId,
                transaction.amount,
                transaction.currency,
                transaction.merchant,
                transaction.description,
                transaction.transactionTime,
                transaction.processedTime,
                transaction.status.name(),
                transaction.riskLevel.name(),
                dailyTotal,
                transactionCount,
                notes,
                transaction.isFraudAlert
        );
    }

    /**
     * Mengambil transaksi berdasarkan user ID
     */
    public List<Transaction> getTransactionsByUserId(String userId) {
        return Transaction.find("userId", userId).list();
    }

    /**
     * Mengambil transaksi berdasarkan status
     */
    public List<Transaction> getTransactionsByStatus(TransactionStatus status) {
        return Transaction.find("status", status).list();
    }

    // Inner classes untuk hasil processing
    public static class ProcessedTransaction {
        public final String transactionId;
        public final String userId;
        public final BigDecimal amount;
        public final String currency;
        public final String merchant;
        public final String description;
        public final LocalDateTime transactionTime;
        public final LocalDateTime processedTime;
        public final String status;
        public final String riskLevel;
        public final BigDecimal dailyTotal;
        public final long transactionCount;
        public final String processingNotes;
        public final boolean isFraudAlert;

        public ProcessedTransaction(String transactionId, String userId, BigDecimal amount,
                                    String currency, String merchant, String description,
                                    LocalDateTime transactionTime, LocalDateTime processedTime,
                                    String status, String riskLevel, BigDecimal dailyTotal,
                                    long transactionCount, String processingNotes, boolean isFraudAlert) {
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
            this.transactionCount = transactionCount;
            this.processingNotes = processingNotes;
            this.isFraudAlert = isFraudAlert;
        }
    }

    private static class RiskAnalysis {
        public RiskLevel riskLevel = RiskLevel.LOW;
        public boolean isFraud = false;
        public String notes = "";
        public BigDecimal dailyTotal = BigDecimal.ZERO;
        public long transactionCount = 0;
    }
}