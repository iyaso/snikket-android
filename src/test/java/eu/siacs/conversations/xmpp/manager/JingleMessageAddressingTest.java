package eu.siacs.conversations.xmpp.manager;

import eu.siacs.conversations.xmpp.Jid;
import im.conversations.android.xmpp.model.jingle.Jingle;
import im.conversations.android.xmpp.model.jingle.Reason;
import im.conversations.android.xmpp.model.jmi.Reject;
import im.conversations.android.xmpp.model.stanza.Message;
import org.junit.Assert;
import org.junit.Test;

public class JingleMessageAddressingTest {

    @Test
    public void acceptsFullBareAndNullTargetsForOurAccount() {
        final Jid accountFull = Jid.of("alice@chat.example.org/Snikket.android");
        final Jid accountBare = Jid.of("alice@chat.example.org");
        final Jid otherDevice = Jid.of("alice@chat.example.org/Snikket.ios");
        final Jid otherUser = Jid.of("bob@chat.example.org/Phone");

        Assert.assertTrue(JingleManager.isAddressedToUs(accountFull, accountFull));
        Assert.assertTrue(JingleManager.isAddressedToUs(accountBare, accountFull));
        Assert.assertTrue(JingleManager.isAddressedToUs(null, accountFull));
        Assert.assertFalse(JingleManager.isAddressedToUs(otherDevice, accountFull));
        Assert.assertFalse(JingleManager.isAddressedToUs(otherUser, accountFull));
        Assert.assertFalse(JingleManager.isAddressedToUs(accountFull, null));
    }

    @Test
    public void rejectPacketIncludesSessionIdAndDeclineReason() {
        final Jid peer = Jid.of("bob@chat.example.org/Snikket.ios");
        final Message packet =
                JingleMessageManager.buildRejectPacket(peer, "sid-1234", new Reason.Decline());

        Assert.assertEquals(Message.Type.CHAT, packet.getType());
        Assert.assertEquals(peer, packet.getTo());
        final Reject reject = packet.getExtension(Reject.class);
        Assert.assertNotNull(reject);
        Assert.assertEquals("sid-1234", reject.getSessionId());
        final Jingle.Reason reasonWrapper = reject.getOnlyExtension(Jingle.Reason.class);
        Assert.assertNotNull(reasonWrapper);
        Assert.assertNotNull(reasonWrapper.getOnlyExtension(Reason.Decline.class));
    }

    @Test
    public void rejectPacketSupportsBusyReason() {
        final Jid peer = Jid.of("bob@chat.example.org/Snikket.ios");
        final Message packet =
                JingleMessageManager.buildRejectPacket(peer, "sid-busy", new Reason.Busy());

        final Reject reject = packet.getExtension(Reject.class);
        Assert.assertNotNull(reject);
        final Jingle.Reason reasonWrapper = reject.getOnlyExtension(Jingle.Reason.class);
        Assert.assertNotNull(reasonWrapper);
        Assert.assertNotNull(reasonWrapper.getOnlyExtension(Reason.Busy.class));
    }

    @Test
    public void retractPacketIncludesCancelReasonAndStoreHint() {
        final Jid peer = Jid.of("bob@chat.example.org");
        final Message packet = JingleMessageManager.buildRetractPacket(peer, "sid-cancel");

        Assert.assertEquals(Message.Type.CHAT, packet.getType());
        Assert.assertEquals(peer, packet.getTo());
        final var retract =
                packet.getExtension(im.conversations.android.xmpp.model.jmi.Retract.class);
        Assert.assertNotNull(retract);
        Assert.assertEquals("sid-cancel", retract.getSessionId());
        final Jingle.Reason reasonWrapper = retract.getOnlyExtension(Jingle.Reason.class);
        Assert.assertNotNull(reasonWrapper);
        Assert.assertNotNull(reasonWrapper.getOnlyExtension(Reason.Cancel.class));
        Assert.assertNotNull(
                packet.getExtension(im.conversations.android.xmpp.model.hints.Store.class));
    }

    @Test
    public void staleDelayedProposeDetection() {
        final long now = 1_700_000_000_000L;
        final Message live = new Message(Message.Type.CHAT);
        Assert.assertFalse(JingleMessageManager.isStaleDelayedPropose(live, now - 120_000L, now));

        final Message recentDelayed = new Message(Message.Type.CHAT);
        recentDelayed.addChild("delay", "urn:xmpp:delay").setAttribute("stamp", "2023-11-14T22:13:10Z");
        Assert.assertFalse(
                JingleMessageManager.isStaleDelayedPropose(recentDelayed, now - 10_000L, now));

        final Message staleDelayed = new Message(Message.Type.CHAT);
        staleDelayed.addChild("delay", "urn:xmpp:delay").setAttribute("stamp", "2023-11-14T22:12:00Z");
        Assert.assertTrue(
                JingleMessageManager.isStaleDelayedPropose(staleDelayed, now - 60_000L, now));
    }
}
