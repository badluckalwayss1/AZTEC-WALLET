-- Require every journal transaction to balance per asset before COMMIT.
-- Amounts are integer atomic units; do not store floating-point money values.
CREATE OR REPLACE FUNCTION assert_ledger_group_balanced()
RETURNS trigger AS $$
DECLARE
  entry_count BIGINT;
  unbalanced_count BIGINT;
BEGIN
  SELECT COUNT(*) INTO entry_count
  FROM ledger_entries
  WHERE transaction_group = NEW.transaction_group;

  IF entry_count < 2 THEN
    RAISE EXCEPTION 'ledger transaction % must contain at least two entries', NEW.transaction_group;
  END IF;

  SELECT COUNT(*) INTO unbalanced_count
  FROM (
    SELECT asset_code
    FROM ledger_entries
    WHERE transaction_group = NEW.transaction_group
    GROUP BY asset_code
    HAVING
      COALESCE(SUM(amount) FILTER (WHERE direction = 'debit'), 0)
      <>
      COALESCE(SUM(amount) FILTER (WHERE direction = 'credit'), 0)
  ) AS unbalanced_assets;

  IF unbalanced_count > 0 THEN
    RAISE EXCEPTION 'ledger transaction % is not balanced per asset', NEW.transaction_group;
  END IF;

  RETURN NULL;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS ledger_entries_balance_check ON ledger_entries;
CREATE CONSTRAINT TRIGGER ledger_entries_balance_check
AFTER INSERT ON ledger_entries
DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW
EXECUTE FUNCTION assert_ledger_group_balanced();

COMMENT ON FUNCTION assert_ledger_group_balanced() IS
  'Deferred double-entry control: each transaction group must contain at least two entries and debit/credit totals must match for every asset.';
