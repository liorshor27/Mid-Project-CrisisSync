package client.control;

import client.model.AssignedTask;
import client.model.CostSummary;
import client.model.EventItem;
import client.model.EventType;
import client.model.LoadPreview;
import client.model.ReportData;
import client.model.ReportType;
import client.model.ResourceItem;
import client.model.ResourceKind;
import client.model.UserAccount;
import client.model.UserRole;

import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Everything the screens need from the server. The screens know only this interface, so they hold
 * no business logic. Now it is implemented by client.demo.DemoService with sample data; later an
 * implementation that sends the requests through OCSF can replace it without changing any screen.
 *
 * Reading methods return the data the client already has. Actions are answered later, because
 * with a real server the answer arrives from the network.
 */
public interface CrisisSyncService {

    // ----- connection and sign in -----
    CompletableFuture<Result> connect(String host, int port);

    boolean isConnected();

    /** On success, onSignedIn receives the account before the future is completed. */
    CompletableFuture<Result> login(String username, String password, Consumer<UserAccount> onSignedIn);

    void addListener(ServiceListener listener);

    void removeListener(ServiceListener listener);

    /** Returns, once, the alerts that wait for this user. */
    List<Alert> takeAlerts(UserAccount user);

    // ----- reading -----
    /** Open events. A Field Commander gets only the events in which they command a task. */
    List<EventItem> getOpenEvents(UserAccount user);

    /** All events, open and past, newest first. */
    List<EventItem> getEventHistory();

    List<ResourceItem> getResources();

    /** Available resources of one kind, nearest to the city first. */
    List<ResourceItem> getAvailable(ResourceKind kind, String city);

    /** The active task that uses this resource, or null. */
    AssignedTask getAssignedTask(ResourceItem resource);

    List<UserAccount> getUsers();

    CostSummary getCosts(EventItem event);

    // ----- dispatcher -----
    CompletableFuture<Result> openEvent(UserAccount by, String name, EventType type, String city, String address);

    CompletableFuture<Result> createTask(UserAccount by, int eventId, String name, int estimatedMinutes,
                                         Set<Integer> prerequisites, List<ResourceKind> requirements);

    CompletableFuture<Result> setPrerequisites(UserAccount by, int taskId, Set<Integer> prerequisites);

    /** Reserves the whole package or nothing. resourceIds are in the order of the package lines. */
    CompletableFuture<Result> reservePackage(UserAccount by, int taskId, List<Integer> resourceIds);

    CompletableFuture<Result> autoAllocate(UserAccount by, int taskId);

    CompletableFuture<Result> assignReplacement(UserAccount by, int taskId, int requirementIndex, int resourceId);

    CompletableFuture<Result> waiveRequirement(UserAccount by, int taskId, int requirementIndex);

    CompletableFuture<Result> cancelTask(UserAccount by, int taskId);

    CompletableFuture<Result> cancelEvent(UserAccount by, int eventId);

    CompletableFuture<Result> closeEvent(UserAccount by, int eventId);

    // ----- field commander and crew member -----
    CompletableFuture<Result> reportCompletion(UserAccount by, int taskId);

    CompletableFuture<Result> reportMalfunction(UserAccount by, int taskId, int equipmentId);

    CompletableFuture<Result> startShift(UserAccount by, boolean available);

    CompletableFuture<Result> reportReadiness(UserAccount by, boolean available);

    // ----- logistics officer -----
    /** Faulty equipment, or a person who is not available (then a reason is required). */
    CompletableFuture<Result> takeOutOfService(UserAccount by, int resourceId, String reason);

    CompletableFuture<Result> returnToService(UserAccount by, int resourceId);

    CompletableFuture<Result> transferEquipment(UserAccount by, int resourceId, String station);

    // ----- system administrator -----
    /** Creates a user (userId 0) or updates one. An empty password keeps the current one. */
    CompletableFuture<Result> saveUser(UserAccount by, int userId, String fullName, String username, UserRole role,
                                       ResourceItem teamMember, String password);

    CompletableFuture<Result> setUserEnabled(UserAccount by, int userId, boolean enabled);

    /** The stored report, or null when it was not generated yet. */
    ReportData getReport(ReportType type, YearMonth month);

    CompletableFuture<Result> requestReport(UserAccount by, ReportType type, YearMonth month);

    /** Checks a CSV or JSON file and changes nothing. */
    LoadPreview checkDataFile(String fileName, String content);

    CompletableFuture<Result> loadInitialData(UserAccount by, LoadPreview preview);
}
