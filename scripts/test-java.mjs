import { gradle } from './release-lib.mjs';
gradle('coverage-report', ['--no-daemon', 'test']);
gradle('forge-agent', ['--no-daemon', 'check']);
gradle('neoforge-agent', ['--no-daemon', 'check']);
