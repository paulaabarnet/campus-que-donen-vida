package cat.campusvida.domain;

public enum Role {
    STUDENT("estudiant"), ADMIN("admin");

    private final String frontendType;

    Role(String frontendType) {
        this.frontendType = frontendType;
    }

    public String frontendType() {
        return frontendType;
    }
}
