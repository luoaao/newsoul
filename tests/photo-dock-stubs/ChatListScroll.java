/**
 * Stand-in for the production conversation-list scroll helper. DockLifecycleTest sits in the
 * default package and runs on a plain JVM with local Activity/View doubles, so every call is a
 * no-op and the parameter is Object.
 */
final class ChatListScroll {
    static int reserved, released;
    static void reserve(Object activity, int extraBottom) { reserved++; }
    static void reserve(Object activity, java.util.function.IntSupplier extraBottom) { reserved++; }
    static void release(Object activity) { released++; }
}
