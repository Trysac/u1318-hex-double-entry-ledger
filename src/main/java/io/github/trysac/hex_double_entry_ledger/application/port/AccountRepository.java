package io.github.trysac.hex_double_entry_ledger.application.port;

import io.github.trysac.hex_double_entry_ledger.domain.Account;
import io.github.trysac.hex_double_entry_ledger.domain.AccountId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Outbound port: stores and loads account aggregates. */
public interface AccountRepository {

  /**
   * Finds an account.
   *
   * @param accountId the identifier to look up
   * @return the account, or an empty optional when it does not exist
   */
  Optional<Account> findById(AccountId accountId);

  /**
   * Stores an account, replacing any previous state.
   *
   * @param account the account to store
   */
  void save(Account account);

  /**
   * Stores several accounts.
   *
   * @param accounts the accounts to store
   */
  default void saveAll(List<Account> accounts) {
    Objects.requireNonNull(accounts, "accounts");
    for (Account account : accounts) {
      save(account);
    }
  }
}
