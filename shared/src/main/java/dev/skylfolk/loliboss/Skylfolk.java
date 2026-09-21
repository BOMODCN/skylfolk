package dev.skylfolk.loliboss;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 全局常量。放在 shared 里，双版本共用。
 */
public final class Skylfolk {

    /** 模组 ID。所有注册名、资源命名空间都用它。 */
    public static final String MODID = "skylfolk";

    public static final Logger LOG = LoggerFactory.getLogger("Skylfolk");

    private Skylfolk() {
    }
}
