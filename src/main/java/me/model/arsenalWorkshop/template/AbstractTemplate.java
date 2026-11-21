package me.model.arsenalWorkshop.template;

public abstract class AbstractTemplate implements Template {
    private final String id;
    private final String displayName;
    private final boolean enabled;
    protected AbstractTemplate(Builder<?> builder) {
        this.id = builder.id;
        this.displayName = builder.displayName;
        this.enabled = builder.enabled;
    }

    @Override
    public final String getId() {
        return id;
    }

    @Override
    public final String getDisplayName() {
        return displayName;
    }

    @Override
    public final boolean isEnabled() {
        return enabled;
    }

    public abstract static class Builder<T extends Builder<T>> {
        protected String id;
        protected String displayName;
        protected boolean enabled = true;

        public T id(String id) {
            this.id = id;
            return self();
        }

        public T displayName(String displayName) {
            this.displayName = displayName;
            return self();
        }

        public T enabled(boolean enabled) {
            this.enabled = enabled;
            return self();
        }

        protected abstract T self();

        public abstract AbstractTemplate build();

    }

}