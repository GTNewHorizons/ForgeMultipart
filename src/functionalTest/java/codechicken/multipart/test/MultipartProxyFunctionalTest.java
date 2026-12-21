package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

import codechicken.multipart.handler.MultipartMod;
import codechicken.multipart.handler.MultipartProxy;
import codechicken.multipart.handler.MultipartProxy_clientImpl;
import codechicken.multipart.handler.MultipartProxy_serverImpl;

class MultipartProxyFunctionalTest {

    @Test
    void dedicatedServerInjectsTheServerProxyAndStripsClientOverrides() throws Exception {
        assertSame(
                MultipartProxy_serverImpl.class,
                MicroblockProxyFunctionalTest.injectedProxy(MultipartMod.class).getClass());
        assertEquals(0, MultipartProxy_clientImpl.class.getDeclaredMethods().length);

        assertNotNull(MultipartProxy.block());
        assertEquals("tile.multipart", MultipartProxy.block().getUnlocalizedName());
        assertNotNull(MultipartProxy.config());
        assertNotNull(MultipartProxy.logger());
    }
}
