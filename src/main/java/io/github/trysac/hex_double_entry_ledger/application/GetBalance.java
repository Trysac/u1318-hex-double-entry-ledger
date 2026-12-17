package io.github.trysac.hex_double_entry_ledger.application;

import io.github.trysac.hex_double_entry_ledger.application.port.AccountRepository;
import io.github.trysac.hex_double_entry_ledger.domain.Account;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import io.github.trysac.hex_double_entry_ledger.domain.InvalidLedgerInputException;
import io.github.trysac.hex_double_entry_ledger.domain.Money;
import java.util.Currency;
import java.util.Objects;

/**
 * Use case: read the balance of one account.
 *
 * <p>The aggregate recomputes its balance from its postings, so the answer always equals the sum of
 * the postings of the account.
 */
public final class GetBalance {

  private final AccountRepository accounts;

  /**
   * Creates the use case.
   *
   * @param accounts outbound port for accounts
   */
  public GetBalance(AccountRepository accounts) {
    this.accounts = Objects.requireNonNull(accounts, "accounts");
  }

  /**
   * Returns the balance of one account.
   *
   * @param accountId the account to read
   * @return the balance and the number of postings behind it
   * @throws InvalidLedgerInputException when the account does not exist
   */
  public Balance handle(AccountId accountId) {
    Objects.requireNonNull(accountId, "accountId");
    Account account =
        accounts
            .findById(accountId)
            .orElseThrow(
                () ->
                    new InvalidLedgerInputException(
                        "LEDGER_ACCOUNT_NOT_FOUND", "unknown account '" + accountId + "'"));
    return new Balance(
        account.id(), account.currency(), account.balance(), account.postings().size());
  }

  /**
   * Balance of one account.
   *
   * @param accountId the account identifier
   * @param currency the currency of the account
   * @param amount the balance, equal to the sum of the postings
   * @param postings how many postings the balance is made of
   */
  public record Balance(AccountId accountId, Currency currency, Money amount, int postings) {

    /**
     * Creates the balance.
     *
     * @param accountId the account identifier
     * @param currency the currency of the account
     * @param amount the balance
     * @param postings how many postings the balance is made of
     */
    public Balance {
      Objects.requireNonNull(accountId, "accountId");
      Objects.requireNonNull(currency, "currency");
      Objects.requireNonNull(amount, "amount");
      if (postings < 0) {
        throw new InvalidLedgerInputException(
            "LEDGER_POSTING_COUNT", "the posting count must not be negative");
      }
    }
  }
}
