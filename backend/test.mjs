// Compatibility entry point for standalone contract checks.
// Hosted CI discovers each *.test.mjs directly in an isolated test process.
import './ai-usage.test.mjs';
import './delivery.test.mjs';
import './profile-sync.test.mjs';
import './cleanup.test.mjs';
import './gmail.test.mjs';
import './mail-ledger.test.mjs';
import './http-contract.test.mjs';
