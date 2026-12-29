package io.wispforest.owo.braid.framework.proxy;

import com.google.common.base.Preconditions;
import io.wispforest.owo.braid.framework.BuildContext;
import io.wispforest.owo.braid.framework.instance.WidgetInstance;
import io.wispforest.owo.braid.framework.widget.TeleportKey;
import io.wispforest.owo.braid.framework.widget.Widget;
import org.jetbrains.annotations.MustBeInvokedByOverriders;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public abstract sealed class WidgetProxy implements BuildContext, Comparable<WidgetProxy> permits ComposedProxy, InstanceWidgetProxy {

    private Widget widget;

    private @Nullable WidgetProxy parent;
    private BuildScope parentBuildScope;

    private int depth = -1;
    private @Nullable ProxyHost host;
    private @Nullable Object slot;
    public Lifecycle lifecycle = Lifecycle.INITIAL;
    protected boolean needsRebuild = true;

    protected Map<Object, InheritedProxy> inheritedProxies = null;
    protected Set<InheritedProxy> dependencies = null;

    public WidgetProxy(Widget widget) {
        this.widget = widget;
        this.widget.freeze();
    }

    public void mount(WidgetProxy parent, @Nullable Object slot) {
        Preconditions.checkArgument(parent.mounted(), "parent proxy must be mounted before its children");

        Preconditions.checkState(this.lifecycle == Lifecycle.INITIAL, "proxy must be in INITIAL lifecycle state when mount() is called");
        this.lifecycle = Lifecycle.LIVE;

        this.parent = parent;
        this.parentBuildScope = parent.buildScope();
        this.setDepth(parent.depth + 1);
        this.slot = slot;
        this.host = parent.host;

        updateInheritance();

        if (widget.key() instanceof TeleportKey key && host != null) {
            host.registerTeleportKey(key, this);
        }
    }

    public void reattach(WidgetProxy newParent, @Nullable Object newSlot) {
        Preconditions.checkArgument(newParent.mounted(), "parent proxy must be mounted before its children");
        Preconditions.checkArgument(newParent.host == host, "cannot reattach a proxy to a tree with a different host");

        Preconditions.checkState(this.lifecycle == Lifecycle.DETACHED, "proxy must be in DETACHED lifecycle state when reattach() is called");
        lifecycle = Lifecycle.LIVE;

        this.parent = newParent;
        this.parentBuildScope = newParent.buildScope();
        this.slot = newSlot;

        activateRecursively(this);
    }

    public void detach() {
        Preconditions.checkState(this.lifecycle == Lifecycle.LIVE, "proxy must be in LIVE lifecycle state when detach() is called");
        lifecycle = Lifecycle.DETACHED;

        deactivateRecursively(this);
        assert host != null;
        host.addInactiveWidgetProxy(this);

        parent = null;
        slot = null;

        visitChildren((c) -> c.slot = null);
    }

    private static void deactivateRecursively(WidgetProxy proxy) {
        proxy.deactivate();
        proxy.visitChildren(WidgetProxy::deactivateRecursively);
    }

    @MustBeInvokedByOverriders
    void deactivate() {
        if (dependencies != null) {
            for (var dependency : dependencies) {
                dependency.removeDependent(this);
            }
        }
        inheritedProxies = null;
        lifecycle = Lifecycle.DETACHED;
    }

    private static void activateRecursively(WidgetProxy proxy) {
        proxy.activate();
        proxy.visitChildren(WidgetProxy::activateRecursively);
    }

    @MustBeInvokedByOverriders
    void activate() {
        lifecycle = Lifecycle.LIVE;

        var hadDependencies = dependencies != null && !dependencies.isEmpty();
        if (dependencies != null) {
            dependencies.clear();
        }

        updateInheritance();

        if (hadDependencies) {
            notifyDependenciesChanged();
        }

        depth = (parent == null ? -1 : parent.depth) + 1;
    }

    @MustBeInvokedByOverriders
    protected void updateInheritance() {
        inheritedProxies = parent == null ? null : parent.inheritedProxies;
    }

    @MustBeInvokedByOverriders
    public void updateSlot(@Nullable Object newSlot) {
        this.slot = newSlot;
    }

    public void unmount() {
        Preconditions.checkState(this.lifecycle == Lifecycle.LIVE || this.lifecycle == Lifecycle.DETACHED, "proxy must be in LIVE or DETACHED lifecycle state when unmount() is called");
        this.lifecycle = Lifecycle.DEAD;

        if (this.dependencies != null) {
            for (var dependency : this.dependencies) {
                if (dependency != null) dependency.removeDependent(this);
            }
        }

        if (widget.key() instanceof TeleportKey key && host != null) {
            host.unregisterTeleportKey(key, this);
        }

        visitChildren(Visitors.UNMOUNT);
    }

    public void forgetChild(WidgetProxy child) {
    }

    public void markNeedsRebuild() {
        if (this.needsRebuild) return;

        this.needsRebuild = true;
        this.buildScope().scheduleRebuild(this);
    }

    public void reassemble() {
        this.markNeedsRebuild();
        this.visitChildren(Visitors.REASSEMBLE);
    }

    // ---

    protected @Nullable WidgetProxy refreshChild(@Nullable WidgetProxy child, @Nullable Widget newWidget, @Nullable Object newSlot) {
        if (newWidget == null) {
            if (child != null) child.detach();
            return null;
        }

        if (child != null && Widget.canUpdate(child.widget, newWidget)) {
            if (!Objects.equals(child.slot, newSlot)) {
                child.updateSlot(newSlot);
            }

            if (child.widget != newWidget) {
                child.updateWidget(newWidget);
            }

            return child;
        } else {
            if (child != null) {
                child.detach();
            }

            return createOrRetakeProxy(newWidget, newSlot);
        }
    }

    private WidgetProxy createOrRetakeProxy(Widget newWidget, @Nullable Object newSlot) {
        var key = newWidget.key();
        var inactiveChild = key instanceof TeleportKey teleportKey
            ? retakeInactiveProxy(teleportKey, newWidget)
            : null;

        if (inactiveChild != null) {
            inactiveChild.reattach(this, newSlot);

            return refreshChild(inactiveChild, newWidget, newSlot);
        } else {
            var newChild = newWidget.proxy();
            newChild.mount(this, newSlot);

            return newChild;
        }
    }

    private WidgetProxy retakeInactiveProxy(TeleportKey key, Widget newWidget) {
        assert host != null;
        var proxy = host.getProxyByTeleportKey(key);
        if (proxy == null) {
            return null;
        }

        if (!Widget.canUpdate(proxy.widget, newWidget)) {
            return null;
        }

        var parent = proxy.parent;
        if (parent != null) {
            parent.forgetChild(proxy);
            proxy.detach();
        }

        host.removeInactiveWidgetProxy(proxy);
        return proxy;
    }

    @MustBeInvokedByOverriders
    public void updateWidget(Widget newWidget) {
        this.widget = newWidget;
        this.widget.freeze();
    }

    public final void rebuild() {
        this.rebuild(false);
    }

    public final void rebuild(boolean force) {
        if (!(force || (this.needsRebuild && this.lifecycle == Lifecycle.LIVE))) return;

        this.doRebuild();
    }

    @MustBeInvokedByOverriders
    protected void doRebuild() {
        this.needsRebuild = false;
    }

    // ---

    @Override
    public <T> @Nullable T getAncestor(Class<T> ancestorClass, Object inheritedKey) {
        var ancestor = this.inheritedProxies != null ? this.inheritedProxies.get(inheritedKey) : null;

        if (ancestor != null) {
            Preconditions.checkArgument(ancestorClass == ancestor.widget().getClass(), "attempted to look up an ancestor using an inheritedKey pointing to one of a different type");

            //noinspection unchecked
            return (T) ancestor.widget();
        }

        return null;
    }

    @Override
    public <T> @Nullable T dependOnAncestor(Class<T> ancestorClass, Object inheritedKey, @Nullable Object dependency) {
        var ancestor = this.inheritedProxies != null ? this.inheritedProxies.get(inheritedKey) : null;
        if (ancestor != null) {
            Preconditions.checkArgument(ancestorClass == ancestor.widget().getClass(), "attempted to look up an ancestor using an inheritedKey pointing to one of a different type");

            if (this.dependencies == null) {
                this.dependencies = new HashSet<>();
            }

            ancestor.addDependency(this, dependency);
            this.dependencies.add(ancestor);

            //noinspection unchecked
            return (T) ancestor.widget();
        }

        return null;
    }

    public void notifyDependenciesChanged() {
        this.markNeedsRebuild();
    }

    // ---

    public abstract void visitChildren(Visitor visitor);

    @Override
    public abstract @Nullable WidgetInstance<?> instance();

    public abstract void notifyDescendantInstance(@Nullable WidgetInstance<?> instance, @Nullable Object slot);

    // ---

    public Widget widget() {
        return this.widget;
    }

    public @Nullable WidgetProxy parent() {
        return this.parent;
    }

    public boolean mounted() {
        return this.parent != null;
    }

    public BuildScope buildScope() {
        Preconditions.checkNotNull(this.parentBuildScope, "parent build scope not set");
        return this.parentBuildScope;
    }

    public @Nullable Object slot() {
        return this.slot;
    }

    public ProxyHost host() {
        return this.host;
    }

    public boolean needsRebuild() {
        return this.needsRebuild;
    }

    public int depth() {
        return this.depth;
    }

    public void setDepth(int depth) {
        if (this.depth == depth) return;

        this.depth = depth;
        this.visitChildren(child -> child.setDepth(this.depth + 1));
    }

    // ---

    /// Set the host of this proxy, reserved for use by
    /// root proxy implementations. In all other scenarios,
    /// the host is to be taken from the parent in [#mount]
    protected void rootSetHost(ProxyHost host) {
        this.host = host;
    }

    // ---

    @Override
    public int compareTo(@NotNull WidgetProxy o) {
        return Integer.compare(this.depth, o.depth);
    }

    // ---

    @FunctionalInterface
    public interface Visitor {
        void visit(WidgetProxy child);
    }

    public enum Lifecycle {
        INITIAL, LIVE, DETACHED, DEAD
    }
}

enum Visitors implements WidgetProxy.Visitor {
    UNMOUNT(WidgetProxy::unmount),
    REASSEMBLE(WidgetProxy::reassemble);

    private final WidgetProxy.Visitor delegate;

    Visitors(WidgetProxy.Visitor delegate) {
        this.delegate = delegate;
    }

    @Override
    public void visit(WidgetProxy child) {
        this.delegate.visit(child);
    }
}
