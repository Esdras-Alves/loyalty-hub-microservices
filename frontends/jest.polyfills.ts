import { randomUUID } from 'node:crypto';
import { TextDecoder, TextEncoder } from 'node:util';

// APIs que todo navegador atual tem, mas o jsdom ainda não.
Object.assign(globalThis, { TextEncoder, TextDecoder });
Object.defineProperty(globalThis.crypto, 'randomUUID', { value: randomUUID });
HTMLDialogElement.prototype.showModal = function showModal() {
  this.open = true;
};
HTMLDialogElement.prototype.close = function close() {
  this.open = false;
};
