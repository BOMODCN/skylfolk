package dev.skylfolk.loliboss.gear;

import dev.skylfolk.loliboss.Skylfolk;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/**
 * Curios 饰品栏的可选兼容（需求 R-24 的"饰品栏也要查"）。
 *
 * <p>刻意<b>不</b>加硬依赖：整段逻辑走反射，Curios 没装就永远返回空列表；
 * 一旦探测失败就永久降级，不会反复抛异常拖慢服务器。
 */
public final class CuriosCompat {

    private static boolean initialised;
    private static boolean available;

    private static Method getCuriosHelper;
    private static Method getEquippedCurios;
    private static Method resolve;
    private static Method getCurios;
    private static Method getStacks;
    private static Method getSlots;
    private static Method getStackInSlot;
    private static Method extractItem;

    private CuriosCompat() {
    }

    private static synchronized void init() {
        if (initialised) {
            return;
        }
        initialised = true;
        if (!ModList.get().isLoaded("curios")) {
            Skylfolk.LOG.info("[skylfolk] 未检测到 Curios，跳过饰品栏扫描");
            return;
        }
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Class<?> helperClass = Class.forName("top.theillusivec4.curios.api.CuriosApi$CuriosHelper");
            Class<?> itemHandlerClass = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");

            getCuriosHelper = api.getMethod("getCuriosHelper");
            getEquippedCurios = helperClass.getMethod("getEquippedCurios", LivingEntity.class);
            resolve = Class.forName("net.minecraftforge.common.util.LazyOptional").getMethod("resolve");
            getCurios = Class.forName("top.theillusivec4.curios.api.type.inventory.ICuriosItemHandler")
                    .getMethod("getCurios");
            getStacks = itemHandlerClass.getMethod("getStacks");
            Class<?> stackHandler = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStackHandler");
            getSlots = stackHandler.getMethod("getSlots");
            getStackInSlot = stackHandler.getMethod("getStackInSlot", int.class);
            extractItem = stackHandler.getMethod("extractItem", int.class, int.class, boolean.class);
            available = true;
            Skylfolk.LOG.info("[skylfolk] 已启用 Curios 饰品栏扫描");
        } catch (Throwable t) {
            available = false;
            Skylfolk.LOG.warn("[skylfolk] Curios 反射探测失败，饰品栏扫描降级为关闭：{}", t.toString());
        }
    }

    public static boolean isAvailable() {
        init();
        return available;
    }

    private static Object invoke(Method method, Object target, Object... args) {
        if (method == null || target == null) {
            return null;
        }
        try {
            method.setAccessible(true);
            return method.invoke(target, args);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 反射取到 ICuriosItemHandler；失败返回 null。 */
    private static Object handler(LivingEntity entity) {
        if (!isAvailable()) {
            return null;
        }
        Object helper = invoke(getCuriosHelper, null);
        Object lazy = invoke(getEquippedCurios, helper, entity);
        if (lazy == null) {
            return null;
        }
        Object optional = invoke(resolve, lazy);
        if (optional instanceof Optional<?> opt) {
            return opt.orElse(null);
        }
        return null;
    }

    /** 饰品栏内的全部物品。 */
    public static List<ItemStack> getEquipped(LivingEntity entity) {
        List<ItemStack> out = new ArrayList<>();
        Object inv = handler(entity);
        if (inv == null) {
            return out;
        }
        Object curios = invoke(getCurios, inv);
        if (!(curios instanceof Map<?, ?> map)) {
            return out;
        }
        for (Object stacksHandler : map.values()) {
            Object stackHandler = invoke(getStacks, stacksHandler);
            if (stackHandler == null) {
                continue;
            }
            Object slotCount = invoke(getSlots, stackHandler);
            if (!(slotCount instanceof Integer slots)) {
                continue;
            }
            for (int i = 0; i < slots; i++) {
                Object stack = invoke(getStackInSlot, stackHandler, i);
                if (stack instanceof ItemStack itemStack && !itemStack.isEmpty()) {
                    out.add(itemStack);
                }
            }
        }
        return out;
    }

    /**
     * 取出与 {@code target} 同类的饰品。
     *
     * @return 真正取出的物品列表（供 Boss 收缴）；没有可取的返回空列表
     */
    public static List<ItemStack> take(LivingEntity entity, ItemStack target) {
        List<ItemStack> taken = new ArrayList<>();
        Object inv = handler(entity);
        if (inv == null) {
            return taken;
        }
        Object curios = invoke(getCurios, inv);
        if (!(curios instanceof Map<?, ?> map)) {
            return taken;
        }
        for (Object stacksHandler : map.values()) {
            Object stackHandler = invoke(getStacks, stacksHandler);
            if (stackHandler == null) {
                continue;
            }
            Object slotCount = invoke(getSlots, stackHandler);
            if (!(slotCount instanceof Integer slots)) {
                continue;
            }
            for (int i = 0; i < slots; i++) {
                Object stack = invoke(getStackInSlot, stackHandler, i);
                if (stack instanceof ItemStack itemStack && !itemStack.isEmpty()
                        && itemStack.getItem() == target.getItem()) {
                    Object extracted = invoke(extractItem, stackHandler, i, itemStack.getCount(), false);
                    if (extracted instanceof ItemStack got && !got.isEmpty()) {
                        taken.add(got);
                    }
                }
            }
        }
        return taken;
    }
}
