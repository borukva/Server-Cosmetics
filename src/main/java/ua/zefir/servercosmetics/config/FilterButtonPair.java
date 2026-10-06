package ua.zefir.servercosmetics.config;

public class FilterButtonPair {
  public final ButtonConfig active;
  public final ButtonConfig inactive;

  public FilterButtonPair(ButtonConfig active, ButtonConfig inactive) {
    this.active = active;
    this.inactive = inactive;
  }
}
