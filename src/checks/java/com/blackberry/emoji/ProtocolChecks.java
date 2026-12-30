package com.blackberry.emoji;

import io.netty.buffer.Unpooled;
import java.util.UUID;

public class ProtocolChecks {
    public static EmojiMod.Display relay(UUID player, Style style, UUID key) {
        var msg=new EmojiMod.Send(style,key);
        var b=Unpooled.buffer();
        try {
            EmojiMod.Send.CODEC.encode(b,msg);
            assert b.readableBytes()==24;
            var server=EmojiMod.Send.CODEC.decode(b);
            assert !b.isReadable() && msg.equals(server);
            var outgoing=new EmojiMod.Display(player,server);
            EmojiMod.Display.CODEC.encode(b,outgoing);
            assert b.readableBytes()==40;
            var incoming=EmojiMod.Display.CODEC.decode(b);
            assert !b.isReadable() && outgoing.equals(incoming);
            return incoming;
        } finally { b.release(); }
    }

    public static void run() {
        var a=UUID.randomUUID();
        var gate=new Gate();
        assert gate.accept(a,0);
        assert !gate.accept(a,999);
        for(int i=1;i<12;i++) assert gate.accept(UUID.randomUUID(),999);
        assert !gate.accept(UUID.randomUUID(),999);
        assert gate.accept(a,1000);
        var style=new Style(2,0xff3838,0x2688fe,6);
        var key=UUID.randomUUID();
        var incoming=relay(a,style,key);
        assert incoming.sender().equals(a) && incoming.body().key().equals(key);
        assert incoming.body().style().equals(style);
        var b=Unpooled.buffer();
        try {
            for(int size:new int[]{0,9,23,25,4105}) {
                b.clear().writeZero(size);
                try { EmojiMod.Send.CODEC.decode(b); throw new AssertionError("request size "+size); }
                catch(IllegalArgumentException expected) { assert b.readerIndex()==0; }
            }
            for(int size:new int[]{0,25,39,41,4121}) {
                b.clear().writeZero(size);
                try { EmojiMod.Display.CODEC.decode(b); throw new AssertionError("display size "+size); }
                catch(IllegalArgumentException expected) { assert b.readerIndex()==0; }
            }
            b.clear().writeZero(24);
            b.setByte(0,255).setByte(7,255);
            var sanitized=EmojiMod.Send.CODEC.decode(b);
            assert sanitized.style().mode()==0 && sanitized.style().effects()==15;
        } finally { b.release(); }
        System.out.println("PASS key-only request + relay: 24 / 40 bytes, identity, style, rate limits, rejection of old and malformed payloads");
    }
}
