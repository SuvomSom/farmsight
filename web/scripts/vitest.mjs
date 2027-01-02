// Starts Vitest from the real path of this folder. On Windows, a terminal may say "e:\" where the
// disk says "E:\". Vitest then loads itself twice and finds no tests.
import { realpathSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

process.chdir(realpathSync.native('.'));
await import(pathToFileURL(realpathSync.native('node_modules/vitest/vitest.mjs')).href);
