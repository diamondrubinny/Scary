// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

import { createRelay } from "./server.js";

const port = Number.parseInt(process.env.PORT ?? "9180", 10);
// Loopback only: the web server in front of it gives it HTTPS and sets X-Real-IP (README.md).
const host = process.env.HOST ?? "127.0.0.1";

const relay = createRelay();
relay.http.listen(port, host, () => {
  console.log(`SCARY sync relay listening on ${host}:${port}`);
});

function stop(): void {
  void relay.close().then(() => process.exit(0));
}
process.on("SIGTERM", stop);
process.on("SIGINT", stop);
