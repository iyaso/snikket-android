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
}
