package edu.hitsz.sky.net;

import edu.hitsz.sky.core.Difficulty;
import edu.hitsz.sky.core.GameState;
import edu.hitsz.sky.core.InputCommand;
import edu.hitsz.sky.core.Mode;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public final class RoomSpectatorSocketTest {
    public static void main(String[] arguments) throws Exception {
        if (arguments.length == 1) {
            run(Integer.parseInt(arguments[0]));
        } else {
            try (RoomServer server = new RoomServer(0)) {
                server.start();
                run(server.port());
            }
        }
        System.out.println("RoomSpectatorSocketTest: spectator seats, read-only views, joining mid-round, and cleanup passed");
    }

    private static void run(int port) throws Exception {
        watchRoom(port, Mode.COOP);
        watchRoom(port, Mode.VERSUS);
    }

    private static void watchRoom(int port, Mode mode) throws Exception {
        try (Connection host = new Connection(port, "Host");
             Connection guest = new Connection(port, "Guest");
             Connection observer = new Connection(port, "Observer")) {
            host.client.create(new RoomOptions(1, Difficulty.NORMAL, mode, false, 82));
            String code = take(host.lobbies, "created room").code;
            observer.client.watch(code);
            Lobby lobby = take(observer.lobbies, "spectator lobby");
            check(lobby.isSpectator() && !lobby.host && lobby.players.size() == 1 && code.equals(lobby.code),
                    "watching does not take the second player seat");
            guest.client.join(code);
            check(!take(guest.lobbies, "guest lobby").isSpectator(), "guest still takes the second player seat");
            check(take(observer.lobbies, "updated spectator lobby").players.size() == 2, "spectator sees both players");
            host.client.start();
            take(host.stories, "host story"); take(guest.stories, "guest story"); take(observer.stories, "spectator story");

            host.client.ready();
            observer.client.ready();
            take(observer.errors, "spectator ready rejected");
            check(observer.frames.poll(180, TimeUnit.MILLISECONDS) == null, "spectator does not satisfy the ready barrier");
            guest.client.ready();
            assertViews(take(observer.frames, "first spectator frame"), mode);

            observer.client.send(InputCommand.move(0, 0, 0));
            observer.client.pause(true);
            observer.client.suspend(true);
            observer.client.retry();
            for (int i = 0; i < 4; i++) take(observer.errors, "spectator command rejected");
            check(observer.pauses.poll() == null, "spectator cannot pause the room");

            host.client.pause(true);
            check(take(observer.pauses, "player pause visible to spectator"), "spectator sees room pause");
            long pausedTick;
            try (Connection late = new Connection(port, "Late spectator")) {
                late.client.watch(code);
                check(take(late.lobbies, "late spectator lobby").isSpectator(), "late viewer assigned a spectator seat");
                take(late.stories, "late spectator story");
                check(take(late.pauses, "late spectator pause"), "late viewer sees the current pause");
                Frame snapshot = take(late.frames, "late spectator snapshot");
                assertViews(snapshot, mode);
                pausedTick = snapshot.state.tick;
            }
            host.client.pause(false);
            check(!take(observer.pauses, "player resumed after spectator left"), "spectator exit leaves the room active");
            awaitTick(observer, pausedTick);

            host.client.pause(true);
            take(observer.pauses, "pause before retry");
            host.client.retry();
            take(host.stories, "host retry story"); take(guest.stories, "guest retry story");
            take(observer.stories, "spectator retry story");
            observer.frames.clear();
            host.client.ready();
            check(observer.frames.poll(180, TimeUnit.MILLISECONDS) == null, "spectator waits for both players during retry");
            guest.client.ready();
            assertViews(take(observer.frames, "first frame after retry"), mode);

            guest.client.close();
            take(observer.disconnects, "spectator notified when a player closes the room");
            take(host.disconnects, "remaining player notified when the room closes");
        }
    }

    private static void assertViews(Frame frame, Mode mode) {
        check(frame.state.mode == mode, "spectator receives the selected mode");
        check("Host".equals(frame.state.pilots.get(0).name), "spectator sees the host's view first");
        if (mode == Mode.COOP) {
            check(frame.rival == null && frame.state.pilots.size() == 2, "co-op spectator sees both players in one world");
        } else {
            check(frame.rival != null && "Guest".equals(frame.rival.pilots.get(0).name), "versus spectator receives both worlds");
        }
    }

    private static void awaitTick(Connection observer, long tick) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
        while (System.nanoTime() < deadline) {
            if (take(observer.frames, "resumed spectator frame").state.tick > tick) return;
        }
        throw new AssertionError("Remaining spectator received no advancing frames");
    }

    private static <T> T take(BlockingQueue<T> queue, String label) throws InterruptedException {
        T result = queue.poll(4, TimeUnit.SECONDS);
        if (result == null) throw new AssertionError("Timed out: " + label);
        return result;
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static final class Frame {
        final GameState state, rival;
        Frame(GameState state, GameState rival) { this.state = state; this.rival = rival; }
    }

    private static final class Connection implements NetClient.Listener, AutoCloseable {
        final NetClient client = new NetClient(this);
        final BlockingQueue<Lobby> lobbies = new LinkedBlockingQueue<>();
        final BlockingQueue<RoomOptions> stories = new LinkedBlockingQueue<>();
        final BlockingQueue<Frame> frames = new LinkedBlockingQueue<>();
        final BlockingQueue<Boolean> pauses = new LinkedBlockingQueue<>();
        final BlockingQueue<String> errors = new LinkedBlockingQueue<>();
        final BlockingQueue<String> disconnects = new LinkedBlockingQueue<>();

        Connection(int port, String name) throws Exception {
            client.connect("127.0.0.1", port, false, name);
            take(lobbies, "connected lobby");
        }

        public void onLobby(Lobby lobby) { lobbies.add(lobby); }
        public void onStory(RoomOptions options) { stories.add(options); }
        public void onFrame(GameState state, GameState rival) { frames.add(new Frame(state, rival)); }
        public void onPaused(boolean paused, String reason) { pauses.add(paused); }
        public void onError(String message) { errors.add(message); }
        public void onDisconnected(String message) { disconnects.add(message); }
        public void close() { client.close(); }
    }
}
