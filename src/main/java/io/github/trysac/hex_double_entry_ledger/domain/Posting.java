package io.github.trysac.hex_double_entry_ledger.domain;

import java.util.Objects;

/**
 * One leg of a journal entry: a signed amount applied to one account.
 *
 * <p>Debits are positive and credits are negative, so the legs of a balanced entry sum to zero.
 *
 * @param accountId the account the amount is applied to
 * @param amount the signed amount
 */
public record Posting(AccountId accountId, Money amount) {

  /**
   * Creates a posting.
   *
   * @param accountId the account the amount is applied to
   * @param amount the signed amount, never zero
   * @throws InvalidLedgerInputException when the amount is zero
   * @throws NullPointerException when an argument is null
   */
  public Posting {
    Objects.requireNonNull(accountId, "accountId");
    Objects.requireNonNull(amount, "amount");
    if (amount.isZero()) {
      throw new InvalidLedgerInputException(
          "LEDGER_ZERO_POSTING", "a posting amount must not be zero");
    }
  }

  /**
   * Creates a debit leg, which increases the balance of the account.
   *
   * @param accountId the account to debit
   * @param amount a strictly positive amount
   * @return the posting
   * @throws InvalidLedgerInputException when the amount is not strictly positive
   */
  public static Posting debit(AccountId accountId, Money amount) {
    Objects.requireNonNull(amount, "amount");
    if (!amount.isPositive()) {
      throw new InvalidLedgerInputException(
          "LEDGER_DEBIT_SIGN", "a debit needs a strictly positive amount");
    }
    return new Posting(accountId, amount);
  }

  /**
   * Creates a credit leg, which decreases the balance of the account.
   *
   * @param accountId the account to credit
   * @param amount a strictly positive amount
   * @return the posting
   * @throws InvalidLedgerInputException when the amount is not strictly positive
   */
  public static Posting credit(AccountId accountId, Money amount) {
    Objects.requireNonNull(amount, "amount");
    if (!amount.isPositive()) {
      throw new InvalidLedgerInputException(
          "LEDGER_CREDIT_SIGN", "a credit needs a strictly positive amount");
    }
    return new Posting(accountId, amount.negated());
  }

  /**
   * Tells whether the posting increases the balance of its account.
   *
   * @return true for a debit
   */
  public boolean isDebit() {
    return amount.isPositive();
  }
}
