// LDLib2 panels in a Minecraft client: the UI adapter, and the element-level waits and actions it is built on.
// The default export is what `blockwright-mcp --ui-adapter @izakyl/blockwright-minecraft/ldlib2` loads.
import { ldlib2Adapter } from "./adapter.js";

export default ldlib2Adapter;
export { ldlib2Adapter, createLdlib2Adapter, ROLE_CLASS_PREFIX, type Ldlib2Adapter, type Ldlib2AdapterOptions } from "./adapter.js";
export { LDLIB2, LDLIB2_JAVA_ROOT } from "./module.js";
export {
  readPanel,
  panelElements,
  elementsOf,
  HOVER_REFRESH_FRAMES,
  waitForElement,
  scrollElementIntoView,
  hoverElement,
  clickElement,
  typeIntoElement,
  type PanelRead,
  type PanelReadOptions,
  type WaitForElementOptions,
  type ScrollIntoViewOptions,
  type HoverElementOptions,
  type HoverElementResult,
  type ClickElementOptions,
  type ClickElementResult,
  type TypeIntoElementOptions,
} from "./panel.js";
export { LDLIB2_SYMBOLS, symbolPath, type PanelHolder } from "./routes.js";
export {
  selectElement,
  aimPoint,
  ancestorsOf,
  childrenOf,
  clippingAncestors,
  visibleBox,
  isActionable,
  isHittable,
  elementsAtPoint,
  elementLabel,
  type Box,
  type Element,
  type ElementSelector,
} from "./rules.js";
