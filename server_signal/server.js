const WebSocket = require('ws');
const server = new WebSocket.Server({ port: 8080 });
const rooms = new Map();

server.on('connection', (socket, req) => {
    const url = new URL(req.url, `http://${req.headers.host}`);
    const roomId = url.searchParams.get('room') || 'default';
    if (!rooms.has(roomId)) rooms.set(roomId, new Set());
    rooms.get(roomId).add(socket);
    console.log(`[${roomId}] cliente conectado (${rooms.get(roomId).size} en sala)`);

    socket.on('message', (message) => {
        rooms.get(roomId).forEach(client => {
            if (client !== socket && client.readyState === WebSocket.OPEN)
                client.send(message.toString());
        });
    });

    socket.on('close', () => {
        rooms.get(roomId)?.delete(socket);
        if (rooms.get(roomId)?.size === 0) rooms.delete(roomId);
        console.log(`[${roomId}] cliente desconectado`);
    });
});

console.log('Signaling server on ws://localhost:8080');
