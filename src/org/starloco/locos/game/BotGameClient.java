package org.starloco.locos.game;

import java.net.SocketAddress;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.apache.mina.core.filterchain.IoFilterChain;
import org.apache.mina.core.future.CloseFuture;
import org.apache.mina.core.future.DefaultCloseFuture;
import org.apache.mina.core.future.DefaultReadFuture;
import org.apache.mina.core.future.DefaultWriteFuture;
import org.apache.mina.core.future.ReadFuture;
import org.apache.mina.core.future.WriteFuture;
import org.apache.mina.core.service.IoHandler;
import org.apache.mina.core.service.IoService;
import org.apache.mina.core.service.TransportMetadata;
import org.apache.mina.core.session.IdleStatus;
import org.apache.mina.core.session.IoSession;
import org.apache.mina.core.session.IoSessionConfig;
import org.apache.mina.core.write.WriteRequest;
import org.apache.mina.core.write.WriteRequestQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.starloco.locos.client.Account;
import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;

/**
 * Lightweight {@link GameClient} implementation used for headless player bots.
 * It satisfies the expectations of {@link org.starloco.locos.common.SocketManager}
 * while swallowing outbound packets so a bot can exist without a real socket.
 */
public final class BotGameClient extends GameClient {

    private static final Logger logger = LoggerFactory.getLogger(BotGameClient.class);

    private final Account account;
    private final BotIoSession session;

    public BotGameClient(Account account) {
        this(account, new BotIoSession());
    }

    private BotGameClient(Account account, BotIoSession session) {
        super(session);
        this.account = account;
        this.session = session;
    }

    @Override
    public Account getAccount() {
        return account;
    }

    @Override
    public IoSession getSession() {
        return session;
    }

    @Override
    public void send(String packet) {
        // Silently drop packets that target the headless bot.
        logger.trace("Dropping packet for bot client: {}", packet);
    }

    /**
     * Accept an incoming duel request on behalf of the controlled bot.
     *
     * @param bot        the bot that is being challenged.
     * @param challenger the challenger that initiated the duel.
     * @return {@code true} if the duel transitioned into a fight, {@code false} otherwise.
     */
    public boolean acceptDuel(Player bot, Player challenger) {
        return DuelService.acceptChallenge(bot, challenger);
    }

    /**
     * Minimal in-memory {@link IoSession} implementation that fulfils the
     * contract expected by {@link SocketManager#send}.
     */
    private static final class BotIoSession implements IoSession {

        private static final AtomicLong IDS = new AtomicLong(-1);

        private final long id = IDS.decrementAndGet();
        private final Map<Object, Object> attributes = new ConcurrentHashMap<>();
        private final CloseFuture closeFuture = new DefaultCloseFuture(this);
        private volatile boolean closing;
        private final long creationTime = System.currentTimeMillis();
        private Object attachment;

        @Override
        public long getId() {
            return id;
        }

        @Override
        public IoService getService() {
            return null;
        }

        @Override
        public IoHandler getHandler() {
            return null;
        }

        @Override
        public IoSessionConfig getConfig() {
            return null;
        }

        @Override
        public IoFilterChain getFilterChain() {
            return null;
        }

        @Override
        public WriteRequestQueue getWriteRequestQueue() {
            return null;
        }

        @Override
        public TransportMetadata getTransportMetadata() {
            return null;
        }

        @Override
        public ReadFuture read() {
            return new DefaultReadFuture(this);
        }

        @Override
        public WriteFuture write(Object message) {
            return DefaultWriteFuture.newWrittenFuture(this);
        }

        @Override
        public WriteFuture write(Object message, SocketAddress remoteAddress) {
            return DefaultWriteFuture.newWrittenFuture(this);
        }

        @Override
        public CloseFuture close(boolean rightNow) {
            closing = true;
            closeFuture.setClosed();
            return closeFuture;
        }

        @Override
        public CloseFuture close() {
            return close(false);
        }

        @Override
        public Object getAttachment() {
            return attachment;
        }

        @Override
        public Object setAttachment(Object attachment) {
            Object previous = this.attachment;
            this.attachment = attachment;
            return previous;
        }

        @Override
        public Object getAttribute(Object key) {
            return attributes.get(key);
        }

        @Override
        public Object getAttribute(Object key, Object defaultValue) {
            return attributes.getOrDefault(key, defaultValue);
        }

        @Override
        public Object setAttribute(Object key, Object value) {
            return attributes.put(key, value);
        }

        @Override
        public Object setAttribute(Object key) {
            return setAttribute(key, Boolean.TRUE);
        }

        @Override
        public Object setAttributeIfAbsent(Object key, Object value) {
            return attributes.putIfAbsent(key, value);
        }

        @Override
        public Object setAttributeIfAbsent(Object key) {
            return setAttributeIfAbsent(key, Boolean.TRUE);
        }

        @Override
        public Object removeAttribute(Object key) {
            return attributes.remove(key);
        }

        @Override
        public boolean removeAttribute(Object key, Object value) {
            return attributes.remove(key, value);
        }

        @Override
        public boolean replaceAttribute(Object key, Object oldValue, Object newValue) {
            return attributes.replace(key, oldValue, newValue);
        }

        @Override
        public boolean containsAttribute(Object key) {
            return attributes.containsKey(key);
        }

        @Override
        public Set<Object> getAttributeKeys() {
            return Collections.unmodifiableSet(attributes.keySet());
        }

        @Override
        public boolean isConnected() {
            return !closing;
        }

        @Override
        public boolean isClosing() {
            return closing;
        }

        @Override
        public boolean isSecured() {
            return false;
        }

        @Override
        public CloseFuture getCloseFuture() {
            return closeFuture;
        }

        @Override
        public SocketAddress getRemoteAddress() {
            return null;
        }

        @Override
        public SocketAddress getLocalAddress() {
            return null;
        }

        @Override
        public SocketAddress getServiceAddress() {
            return null;
        }

        @Override
        public void setCurrentWriteRequest(WriteRequest currentWriteRequest) {
            // No-op
        }

        @Override
        public void suspendRead() {
            // No-op
        }

        @Override
        public void suspendWrite() {
            // No-op
        }

        @Override
        public void resumeRead() {
            // No-op
        }

        @Override
        public void resumeWrite() {
            // No-op
        }

        @Override
        public boolean isReadSuspended() {
            return false;
        }

        @Override
        public boolean isWriteSuspended() {
            return false;
        }

        @Override
        public void updateThroughput(long currentTime, boolean force) {
            // No-op
        }

        @Override
        public long getReadBytes() {
            return 0;
        }

        @Override
        public long getWrittenBytes() {
            return 0;
        }

        @Override
        public long getReadMessages() {
            return 0;
        }

        @Override
        public long getWrittenMessages() {
            return 0;
        }

        @Override
        public double getReadBytesThroughput() {
            return 0;
        }

        @Override
        public double getWrittenBytesThroughput() {
            return 0;
        }

        @Override
        public double getReadMessagesThroughput() {
            return 0;
        }

        @Override
        public double getWrittenMessagesThroughput() {
            return 0;
        }

        @Override
        public int getScheduledWriteMessages() {
            return 0;
        }

        @Override
        public long getScheduledWriteBytes() {
            return 0L;
        }

        @Override
        public Object getCurrentWriteMessage() {
            return null;
        }

        @Override
        public WriteRequest getCurrentWriteRequest() {
            return null;
        }

        @Override
        public long getCreationTime() {
            return creationTime;
        }

        @Override
        public long getLastIoTime() {
            return creationTime;
        }

        @Override
        public long getLastReadTime() {
            return creationTime;
        }

        @Override
        public long getLastWriteTime() {
            return creationTime;
        }

        @Override
        public boolean isIdle(IdleStatus status) {
            return false;
        }

        @Override
        public boolean isReaderIdle() {
            return false;
        }

        @Override
        public boolean isWriterIdle() {
            return false;
        }

        @Override
        public boolean isBothIdle() {
            return false;
        }

        @Override
        public int getIdleCount(IdleStatus status) {
            return 0;
        }

        @Override
        public int getReaderIdleCount() {
            return 0;
        }

        @Override
        public int getWriterIdleCount() {
            return 0;
        }

        @Override
        public int getBothIdleCount() {
            return 0;
        }

        @Override
        public long getLastIdleTime(IdleStatus status) {
            return creationTime;
        }

        @Override
        public long getLastReaderIdleTime() {
            return creationTime;
        }

        @Override
        public long getLastWriterIdleTime() {
            return creationTime;
        }

        @Override
        public long getLastBothIdleTime() {
            return creationTime;
        }
    }
}
