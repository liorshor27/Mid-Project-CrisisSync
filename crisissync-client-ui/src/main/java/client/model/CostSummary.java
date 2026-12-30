package client.model;

/** What is sent to the settlement system when an event is closed. */
public record CostSummary(double personnelHours, double engineHours, int personnelCost, int engineCost, int consumablesCost) {

    public int total() {
        return personnelCost + engineCost + consumablesCost;
    }

}
