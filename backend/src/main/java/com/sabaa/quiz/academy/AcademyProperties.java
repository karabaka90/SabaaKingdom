package com.sabaa.quiz.academy;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.academy")
public class AcademyProperties {

    private boolean enabled = true;
    private boolean seedOnStartup = true;
    private String demoSchoolName = "Balkiss sabaa";
    private String demoSchoolEmail = "balkiss.sabaa@demo.sabaa";
    private String demoSchoolPassword = "Balkiss2026!";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isSeedOnStartup() {
        return seedOnStartup;
    }

    public void setSeedOnStartup(boolean seedOnStartup) {
        this.seedOnStartup = seedOnStartup;
    }

    public String getDemoSchoolName() {
        return demoSchoolName;
    }

    public void setDemoSchoolName(String demoSchoolName) {
        this.demoSchoolName = demoSchoolName;
    }

    public String getDemoSchoolEmail() {
        return demoSchoolEmail;
    }

    public void setDemoSchoolEmail(String demoSchoolEmail) {
        this.demoSchoolEmail = demoSchoolEmail;
    }

    public String getDemoSchoolPassword() {
        return demoSchoolPassword;
    }

    public void setDemoSchoolPassword(String demoSchoolPassword) {
        this.demoSchoolPassword = demoSchoolPassword;
    }
}
