package codechicken.microblock.handler;

import org.apache.logging.log4j.Logger;

import codechicken.microblock.ItemMicroPart;

/** Test access to proxy state that only the lifecycle sets in production. */
public final class MicroblockProxyState {

    private MicroblockProxyState() {}

    public static void setLogger(Logger logger) {
        MicroblockProxy.logger = logger;
    }

    public static void setItemMicro(ItemMicroPart item) {
        MicroblockProxy.itemMicro = item;
    }
}
