package com.example.controller;

import com.example.dto.TransactionDTO;
import com.example.entity.Transaction;
import com.example.service.TransactionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.jboss.logging.Logger;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Path("/api/transactions")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TransactionController {

    private static final Logger LOG = Logger.getLogger(TransactionController.class);

    private final ObjectMapper objectMapper;

    @Inject
    TransactionService transactionService;

    @Inject
    @Channel("raw-transactions")
    Emitter<String> rawTransactionEmitter;

    public TransactionController() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    /**
     * Endpoint untuk mengirim transaksi ke Kafka (simulasi input dari external system)
     */
    @POST
    @Path("/submit")
    public Response submitTransaction(TransactionDTO transactionDTO) {
        try {
            LOG.infof("Received transaction submission: %s", transactionDTO);

            // Generate transaction ID jika belum ada
            if (transactionDTO.transactionId == null || transactionDTO.transactionId.trim().isEmpty()) {
                transactionDTO.transactionId = "TXN-" + UUID.randomUUID().toString();
            }

            // Set transaction time jika belum ada
            if (transactionDTO.transactionTime == null) {
                transactionDTO.transactionTime = LocalDateTime.now();
            }

            // Kirim ke Kafka topic
            String jsonMessage = objectMapper.writeValueAsString(transactionDTO);
            rawTransactionEmitter.send(jsonMessage);

            LOG.infof("Transaction submitted to Kafka: %s", transactionDTO.transactionId);

            return Response.accepted()
                    .entity(new ApiResponse("Transaction submitted successfully", transactionDTO.transactionId))
                    .build();

        } catch (Exception e) {
            LOG.errorf("Error submitting transaction: %s", e.getMessage());
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(new ApiResponse("Failed to submit transaction", e.getMessage()))
                    .build();
        }
    }

    /**
     * Mendapatkan semua transaksi berdasarkan user ID
     */
    @GET
    @Path("/user/{userId}")
    public Response getTransactionsByUser(@PathParam("userId") String userId) {
        try {
            List<Transaction> transactions = transactionService.getTransactionsByUserId(userId);

            return Response.ok(new ApiResponse("Success", transactions)).build();

        } catch (Exception e) {
            LOG.errorf("Error fetching transactions for user %s: %s", userId, e.getMessage());
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(new ApiResponse("Failed to fetch transactions", e.getMessage()))
                    .build();
        }
    }

    /**
     * Mendapatkan transaksi berdasarkan status
     */
    @GET
    @Path("/status/{status}")
    public Response getTransactionsByStatus(@PathParam("status") String status) {
        try {
            Transaction.TransactionStatus transactionStatus = Transaction.TransactionStatus.valueOf(status.toUpperCase());
            List<Transaction> transactions = transactionService.getTransactionsByStatus(transactionStatus);

            return Response.ok(new ApiResponse("Success", transactions)).build();

        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(new ApiResponse("Invalid status", "Valid statuses: PENDING, PROCESSED, FAILED, FRAUD_DETECTED"))
                    .build();
        } catch (Exception e) {
            LOG.errorf("Error fetching transactions by status %s: %s", status, e.getMessage());
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(new ApiResponse("Failed to fetch transactions", e.getMessage()))
                    .build();
        }
    }

    /**
     * Mendapatkan detail transaksi berdasarkan transaction ID
     */
    @GET
    @Path("/{transactionId}")
    public Response getTransactionById(@PathParam("transactionId") String transactionId) {
        try {
            Transaction transaction = Transaction.find("transactionId", transactionId).firstResult();

            if (transaction == null) {
                return Response.status(Response.Status.NOT_FOUND)
                        .entity(new ApiResponse("Transaction not found", transactionId))
                        .build();
            }

            return Response.ok(new ApiResponse("Success", transaction)).build();

        } catch (Exception e) {
            LOG.errorf("Error fetching transaction %s: %s", transactionId, e.getMessage());
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(new ApiResponse("Failed to fetch transaction", e.getMessage()))
                    .build();
        }
    }

    /**
     * Mendapatkan statistik transaksi
     */
    @GET
    @Path("/stats/summary")
    public Response getTransactionStats() {
        try {
            long totalTransactions = Transaction.count();
            long processedTransactions = Transaction.count("status", Transaction.TransactionStatus.PROCESSED);
            long fraudTransactions = Transaction.count("status", Transaction.TransactionStatus.FRAUD_DETECTED);
            long failedTransactions = Transaction.count("status", Transaction.TransactionStatus.FAILED);
            long pendingTransactions = Transaction.count("status", Transaction.TransactionStatus.PENDING);

            TransactionStats stats = new TransactionStats(
                    totalTransactions,
                    processedTransactions,
                    fraudTransactions,
                    failedTransactions,
                    pendingTransactions
            );

            return Response.ok(new ApiResponse("Success", stats)).build();

        } catch (Exception e) {
            LOG.errorf("Error fetching transaction stats: %s", e.getMessage());
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(new ApiResponse("Failed to fetch stats", e.getMessage()))
                    .build();
        }
    }

    /**
     * Endpoint untuk testing - generate sample transaction
     */
    @POST
    @Path("/generate-sample")
    public Response generateSampleTransaction(@QueryParam("userId") String userId,
                                              @QueryParam("amount") BigDecimal amount) {
        try {
            String sampleUserId = userId != null ? userId : "USER-" + UUID.randomUUID().toString().substring(0, 8);
            BigDecimal sampleAmount = amount != null ? amount : new BigDecimal("150000");

            TransactionDTO sampleTransaction = new TransactionDTO(
                    "TXN-" + UUID.randomUUID().toString(),
                    sampleUserId,
                    sampleAmount,
                    "IDR",
                    "Sample Merchant",
                    "Sample transaction for testing",
                    LocalDateTime.now()
            );

            String jsonMessage = objectMapper.writeValueAsString(sampleTransaction);
            rawTransactionEmitter.send(jsonMessage);

            LOG.infof("Generated sample transaction: %s", sampleTransaction.transactionId);

            return Response.accepted()
                    .entity(new ApiResponse("Sample transaction generated", sampleTransaction))
                    .build();

        } catch (Exception e) {
            LOG.errorf("Error generating sample transaction: %s", e.getMessage());
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(new ApiResponse("Failed to generate sample transaction", e.getMessage()))
                    .build();
        }
    }

    // Inner classes untuk response
    public static class ApiResponse {
        public String message;
        public Object data;
        public LocalDateTime timestamp;

        public ApiResponse() {
            this.timestamp = LocalDateTime.now();
        }

        public ApiResponse(String message, Object data) {
            this.message = message;
            this.data = data;
            this.timestamp = LocalDateTime.now();
        }
    }

    public static class TransactionStats {
        public long totalTransactions;
        public long processedTransactions;
        public long fraudTransactions;
        public long failedTransactions;
        public long pendingTransactions;

        public TransactionStats() {}

        public TransactionStats(long totalTransactions, long processedTransactions,
                                long fraudTransactions, long failedTransactions, long pendingTransactions) {
            this.totalTransactions = totalTransactions;
            this.processedTransactions = processedTransactions;
            this.fraudTransactions = fraudTransactions;
            this.failedTransactions = failedTransactions;
            this.pendingTransactions = pendingTransactions;
        }
    }
}