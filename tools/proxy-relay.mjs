import net from "node:net";

const targetPort = Number(process.argv[2] ?? 7897);
const listenPort = Number(process.argv[3] ?? targetPort + 1);
const targetHost = "127.0.0.1";
const listenHost = "127.0.0.1";

if (!Number.isInteger(targetPort) || !Number.isInteger(listenPort)) {
  throw new Error("Proxy ports must be integers.");
}

const server = net.createServer((client) => {
  const upstream = net.connect({ host: targetHost, port: targetPort });
  console.log(`client connected from ${client.remoteAddress}:${client.remotePort}`);

  const closeBoth = () => {
    client.destroy();
    upstream.destroy();
  };

  client.on("error", closeBoth);
  upstream.on("connect", () => {
    console.log(`upstream connected to ${targetHost}:${targetPort}`);
  });
  upstream.on("error", (error) => {
    console.log(`upstream error: ${error.message}`);
    closeBoth();
  });
  client.pipe(upstream);
  upstream.pipe(client);
});

server.listen(listenPort, listenHost, () => {
  console.log(`FAwoo proxy relay ${listenHost}:${listenPort} -> ${targetHost}:${targetPort}`);
});

const shutdown = () => server.close(() => process.exit(0));
process.on("SIGINT", shutdown);
process.on("SIGTERM", shutdown);
