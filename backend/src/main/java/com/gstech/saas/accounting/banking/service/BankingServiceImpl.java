package com.gstech.saas.accounting.banking.service;

import com.gstech.saas.accounting.banking.dto.BankAccountRequest;
import com.gstech.saas.accounting.banking.dto.BankAccountResponse;
import com.gstech.saas.accounting.banking.model.Banking;
import com.gstech.saas.accounting.banking.repository.BankingRepository;
import com.gstech.saas.accounting.coa.dto.AccountType;
import com.gstech.saas.accounting.coa.model.Coa;
import com.gstech.saas.accounting.coa.repository.CoaRepository;
import com.gstech.saas.associations.association.model.Association;
import com.gstech.saas.associations.association.repository.AssociationRepository;
import com.gstech.saas.platform.exception.BankingExceptions;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BankingServiceImpl implements BankingService {

    private final BankingRepository     bankingRepository;
    private final AssociationRepository associationRepository;
    private final CoaRepository coaRepository;
    private final com.gstech.saas.accounting.ledger.repository.LedgerRepository ledgerRepository;
    private final com.gstech.saas.accounting.journal.service.JournalService journalService;

    // ── LIST ─────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<BankAccountResponse> listAccounts(Long associationId) {
        Long tenantId = TenantContext.get();
        List<Banking> accounts = (associationId != null)
                ? bankingRepository.findByTenantIdAndAssociationId(tenantId, associationId)
                : bankingRepository.findByTenantId(tenantId);
        return accounts.stream().map(this::mapToResponse).toList();
    }

    // ── GET BY ID ─────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public BankAccountResponse getAccountById(Long id) {
        return mapToResponse(findOwnedBanking(id));
    }

    // ── CREATE ────────────────────────────────────────────────────────────────

    // REPLACE createAccount():
    @Override
    @Transactional
    public BankAccountResponse createAccount(BankAccountRequest request) {

        if (request.accountNumber() == null || request.accountNumber().isBlank()) {
            throw new IllegalArgumentException("Account number is required");
        }

        validateRoutingNumber(request.routingNumber());
        Association association = associationRepository.findById(request.associationId())
                .orElseThrow(() -> new RuntimeException("Association not found"));

        Banking banking = Banking.builder()
                .associationId(request.associationId())
                .association(association)
                .bankAccountName(request.bankAccountName())
                .accountType(request.accountType())
                .country(request.country() != null ? request.country() : "United States")
                .routingNumber(request.routingNumber())
                .accountNumberMasked(mask(request.accountNumber()))
                .accountNotes(request.accountNotes())
                .checkPrintingEnabled(request.checkPrintingEnabled() != null
                        ? request.checkPrintingEnabled() : false)
                // the opening balance is posted to the ledger below; the balance shown is the ledger total
                .balance(BigDecimal.ZERO)
                .openingBalanceDate(request.openingBalanceDate())
                .build();

        banking = bankingRepository.save(banking); // first save — need the generated id for the COA code

        Coa coa = Coa.builder()
                .accountCode("BANK-" + banking.getId())
                .accountName(banking.getBankAccountName())
                .accountType(AccountType.ASSETS)
                .notes("Auto-created GL account for bank account: " + banking.getBankAccountName())
                .build();
        coa = coaRepository.save(coa);

        banking.setCoaAccountId(coa.getId());
        banking = bankingRepository.save(banking);

        if (request.balance() != null && request.balance().signum() > 0) {
            postOpeningBalance(banking, request.balance(),
                    request.openingBalanceDate() != null ? request.openingBalanceDate() : java.time.LocalDate.now());
        }

        return mapToResponse(banking);
    }

    /** Dr bank GL account / Cr Opening Balance Equity, dated the opening balance date. */
    private void postOpeningBalance(Banking banking, BigDecimal amount, java.time.LocalDate date) {
        Long tenantId = TenantContext.get();
        Coa equity = coaRepository.findFirstByTenantIdAndAccountTypeAndIsDeletedFalse(tenantId, AccountType.EQUITY)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Add an equity account (e.g. Opening Balance Equity) in the Chart of Accounts before entering an opening balance"));
        java.util.List<com.gstech.saas.accounting.journal.dto.JournalLineRequest> lines = new java.util.ArrayList<>();
        lines.add(new com.gstech.saas.accounting.journal.dto.JournalLineRequest(
                banking.getCoaAccountId(), "Opening balance", amount, BigDecimal.ZERO,
                com.gstech.saas.accounting.ledger.dto.LedgerSourceType.OTHER,
                com.gstech.saas.accounting.ledger.dto.LineBasis.BOTH, null));
        lines.add(new com.gstech.saas.accounting.journal.dto.JournalLineRequest(
                equity.getId(), "Opening balance", BigDecimal.ZERO, amount,
                com.gstech.saas.accounting.ledger.dto.LedgerSourceType.OTHER,
                com.gstech.saas.accounting.ledger.dto.LineBasis.BOTH, null));
        journalService.create(new com.gstech.saas.accounting.journal.dto.CreateJournalRequest(
                date, banking.getAssociationId(), "Opening balance - " + banking.getBankAccountName(), null, lines));
    }

    @Override
    @Transactional
    public BankAccountResponse setActive(Long id, boolean active) {
        Banking banking = findOwnedBanking(id);
        banking.setActive(active);
        return mapToResponse(bankingRepository.save(banking));
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────

    /**
     * Updates a bank account.
     *
     * Account number handling:
     *   - If request.changeAccountNumber() == true AND request.accountNumber() is provided:
     *     re-mask and store the new account number.
     *   - Otherwise: keep the existing masked value unchanged.
     *
     * This prevents the UI from accidentally sending the masked "****XXXX" value
     * back through mask(), which would store "****XXXX" as if it were a real number.
     */
    @Override
    @Transactional
    public BankAccountResponse updateAccount(Long id, BankAccountRequest request) {
        Banking banking = findOwnedBanking(id);
        Association association = associationRepository.findById(request.associationId())
                .orElseThrow(() -> new RuntimeException("Association not found"));

        validateRoutingNumber(request.routingNumber());

        banking.setAssociationId(request.associationId());
        banking.setAssociation(association);
        banking.setBankAccountName(request.bankAccountName());
        banking.setAccountType(request.accountType());
        banking.setCountry(request.country() != null ? request.country() : "United States");
        banking.setRoutingNumber(request.routingNumber());

        // Only re-mask if the caller explicitly says they're changing the account number
        boolean changingAccountNumber =
                Boolean.TRUE.equals(request.changeAccountNumber())
                        && request.accountNumber() != null
                        && !request.accountNumber().isBlank();

        if (changingAccountNumber) {
            banking.setAccountNumberMasked(mask(request.accountNumber()));
        }
        // else: keep existing banking.accountNumberMasked unchanged

        banking.setAccountNotes(request.accountNotes());
        banking.setCheckPrintingEnabled(request.checkPrintingEnabled() != null
                ? request.checkPrintingEnabled() : false);

        // The balance is derived from the ledger, so it is not overwritten here.

        // Self-heal: a bank account created before V6/V11 (or one the backfill
        // somehow missed) can still have no linked GL account. Give it one on
        // the next edit rather than leaving it permanently unpostable — this
        // is what RecordTransactionPage now tells the user to do.
        if (banking.getCoaAccountId() == null) {
            Coa coa = Coa.builder()
                    .accountCode("BANK-" + banking.getId())
                    .accountName(banking.getBankAccountName())
                    .accountType(AccountType.ASSETS)
                    .notes("Auto-created GL account for bank account: " + banking.getBankAccountName())
                    .build();
            coa = coaRepository.save(coa);
            banking.setCoaAccountId(coa.getId());
        }

        return mapToResponse(bankingRepository.save(banking));
    }

    // ── DELETE ────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public void deleteAccount(Long id) {
        Banking banking = findOwnedBanking(id);
        if (hasTransactions(banking)) {
            throw new IllegalStateException(
                    "This bank account has transactions and cannot be deleted. Inactivate it instead.");
        }
        bankingRepository.delete(banking);
    }

    @Override
    @Transactional
    public void bulkDeleteAccounts(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return;
        ids.forEach(this::deleteAccount);
    }

    // ── BALANCE UPDATE ────────────────────────────────────────────────────────

    @Override
    @Transactional
    public BankAccountResponse updateBalance(Long id, BigDecimal balance) {
        if (balance == null) throw new IllegalArgumentException("Balance cannot be null");
        Banking banking = findOwnedBanking(id);
        banking.setBalance(balance);
        return mapToResponse(bankingRepository.save(banking));
    }

    // ── HELPERS ───────────────────────────────────────────────────────────────

    /** Any ledger line other than the opening balance counts as a transaction. */
    private boolean hasTransactions(Banking banking) {
        if (banking.getCoaAccountId() == null) return false;
        Long tenantId = TenantContext.get();
        long lines = ledgerRepository.countByAccount(tenantId, banking.getCoaAccountId());
        // an opening balance alone (2 basis rows) does not block deletion
        return lines > 2;
    }

    private BigDecimal currentBalance(Banking banking) {
        if (banking.getCoaAccountId() == null) return banking.getBalance();
        return ledgerRepository.netDebitByAccountAndBasis(
                TenantContext.get(), banking.getCoaAccountId(),
                com.gstech.saas.accounting.ledger.dto.AccountingBasis.ACCRUAL);
    }

    private BankAccountResponse mapToResponse(Banking banking) {
        return new BankAccountResponse(
                banking.getId(),
                banking.getAssociationId(),
                banking.getAssociation() != null ? banking.getAssociation().getName() : null,
                banking.getBankAccountName(),
                banking.getAccountType(),
                banking.getCountry(),
                banking.getRoutingNumber(),
                banking.getAccountNumberMasked(),
                banking.getAccountNotes(),
                banking.getCheckPrintingEnabled(),
                currentBalance(banking),
                banking.getCoaAccountId(),
                banking.getCreatedAt(),
                banking.getActive() == null || banking.getActive(),
                hasTransactions(banking)
        );
    }

    private Banking findOwnedBanking(Long id) {
        return bankingRepository
                .findByIdAndTenantId(id, TenantContext.get())
                .orElseThrow(() -> BankingExceptions.notFound(id));
    }

    private void validateRoutingNumber(String routingNumber) {
        if (!routingNumber.matches("\\d{9}")) {
            throw new IllegalArgumentException("Routing number must be exactly 9 digits");
        }
    }

    /**
     * Masks account number — only "****XXXX" is ever stored.
     * Full number is discarded immediately after this call.
     */
    private String mask(String accountNumber) {
        String last4 = accountNumber.substring(accountNumber.length() - 4);
        return "****" + last4;
    }
}