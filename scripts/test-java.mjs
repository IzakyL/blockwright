import { gradle } from './release-lib.mjs';
gradle('coverage-report', ['--no-daemon', 'test']);
gradle('agent/forge-1.20.1', ['--no-daemon', 'check']);
gradle('agent/neoforge-1.21.1', ['--no-daemon', 'check']);
