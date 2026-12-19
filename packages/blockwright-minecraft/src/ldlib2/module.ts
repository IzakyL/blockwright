import { JAVA_ROOT } from "../core/modules.js";
import { CLIENT, defineModule } from "../index.js";

export const LDLIB2_JAVA_ROOT = JAVA_ROOT;

/**
 * The LDLib2 module: reading a panel reflectively, the selection and hit rules, and the in-game checks
 * built on them. Client-only; it reaches LDLib2 only through the paths the TS side sends, so it loads without LDLib2 on the classpath.
 */
export const LDLIB2 = defineModule("blockwright.ldlib2", { requires: [CLIENT], roles: ["client"] });
