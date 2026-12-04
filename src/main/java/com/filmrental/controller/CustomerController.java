package com.filmrental.controller;

import com.filmrental.entity.Customer;
import com.filmrental.service.CustomerService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@SuppressWarnings("rawtypes")
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    // SCREEN 1: Customer Master Table
    @GetMapping({"/customers", "/workspace/customers", "/workspace/ranjan"})
    public String workspace(@RequestParam(defaultValue = "") String search,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "10") int size,
                            @RequestParam(required = false) Integer selectedId,
                            Model model) {
        int safePage = Math.max(0, page);
        int safeSize = (size == 5 || size == 10 || size == 20) ? size : 10;

        long total = service.countCustomers(search);
        int totalPages = Math.max(1, (int) Math.ceil((double) total / safeSize));
        if (safePage >= totalPages) {
            safePage = totalPages - 1;
        }

        List rows = service.listCustomers(search, safePage, safeSize);
        Map<String, Object> selected = service.findCustomerRow(selectedId);

        model.addAttribute("member", service.memberMetadata());
        model.addAttribute("columns", service.tableColumns());
        model.addAttribute("rows", rows);
        model.addAttribute("selected", selected);
        model.addAttribute("related", selected != null ? service.relatedGroups((Integer) selected.get("id")) : List.of());
        model.addAttribute("search", search);
        model.addAttribute("page", safePage);
        model.addAttribute("size", safeSize);
        model.addAttribute("total", total);
        model.addAttribute("totalPages", totalPages);
        return "workspace";
    }

    // SCREEN 2: Show Add New Customer Form
    @GetMapping({"/customers/new", "/workspace/customers/new"})
    public String newForm(Model model) {
        Map<String, Object> defaults = new HashMap<>();
        defaults.put("firstName", "");
        defaults.put("lastName", "");
        defaults.put("email", "");
        defaults.put("storeId", "1");
        defaults.put("addressId", "5");

        populateFormModel(model, "Screen 2", "Add New Customer", "/workspace/customers/new", "Save record", defaults, null);
        return "record-form";
    }

    // SCREEN 2: Save New Customer to MySQL
    @PostMapping({"/customers/new", "/workspace/customers/new"})
    public String create(@RequestParam(defaultValue = "") String firstName,
                         @RequestParam(defaultValue = "") String lastName,
                         @RequestParam(defaultValue = "") String email,
                         @RequestParam(defaultValue = "1") String storeId,
                         @RequestParam(defaultValue = "5") String addressId,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        try {
            Customer saved = service.createCustomer(firstName, lastName, email, storeId, addressId);
            redirectAttributes.addFlashAttribute("message", "Added customer " + saved.getFirstName() + " " + saved.getLastName() + " (ID: " + saved.getId() + ").");
            return "redirect:/workspace/customers?selectedId=" + saved.getId();
        } catch (IllegalArgumentException ex) {
            Map<String, Object> values = Map.of(
                    "firstName", firstName,
                    "lastName", lastName,
                    "email", email,
                    "storeId", storeId,
                    "addressId", addressId
            );
            populateFormModel(model, "Screen 2", "Add New Customer", "/workspace/customers/new", "Save record", values, ex.getMessage());
            return "record-form";
        }
    }

    // SCREEN 3: Show Edit Customer Form
    @GetMapping("/workspace/customers/records/{id}/edit")
    public String editForm(@PathVariable Integer id, Model model) {
        Map<String, Object> row = service.findCustomerRow(id);
        if (row == null) {
            return "redirect:/workspace/customers";
        }
        Map<String, Object> values = Map.of(
                "firstName", row.get("firstName"),
                "lastName", row.get("lastName"),
                "email", row.get("email") == null ? "" : row.get("email"),
                "storeId", String.valueOf(row.get("storeId")),
                "addressId", String.valueOf(row.get("addressId"))
        );
        populateFormModel(model, "Screen 3", "Edit Customer", "/workspace/customers/records/" + id + "/edit", "Save changes", values, null);
        return "record-form";
    }

    // SCREEN 3: Update Customer in MySQL
    @PostMapping("/workspace/customers/records/{id}/edit")
    public String update(@PathVariable Integer id,
                         @RequestParam(defaultValue = "") String firstName,
                         @RequestParam(defaultValue = "") String lastName,
                         @RequestParam(defaultValue = "") String email,
                         @RequestParam(defaultValue = "1") String storeId,
                         @RequestParam(defaultValue = "5") String addressId,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        try {
            Customer updated = service.updateCustomer(id, firstName, lastName, email, storeId, addressId);
            redirectAttributes.addFlashAttribute("message", "Updated customer " + updated.getFirstName() + " " + updated.getLastName() + ".");
            return "redirect:/workspace/customers?selectedId=" + id;
        } catch (IllegalArgumentException ex) {
            Map<String, Object> values = Map.of(
                    "firstName", firstName,
                    "lastName", lastName,
                    "email", email,
                    "storeId", storeId,
                    "addressId", addressId
            );
            populateFormModel(model, "Screen 3", "Edit Customer", "/workspace/customers/records/" + id + "/edit", "Save changes", values, ex.getMessage());
            return "record-form";
        }
    }

    // SCREEN 4: Show Full Customer Details & Related Rentals/Payments
    @GetMapping("/workspace/customers/records/{id}")
    public String showRecords(@PathVariable Integer id, Model model) {
        Map<String, Object> row = service.findCustomerRow(id);
        if (row == null) {
            return "redirect:/workspace/customers";
        }
        List fields = List.of(
                Map.of("label", "Customer ID", "original", row.get("id"), "finalValue", row.get("id"), "changed", false),
                Map.of("label", "First Name", "original", row.get("firstName"), "finalValue", row.get("firstName"), "changed", false),
                Map.of("label", "Last Name", "original", row.get("lastName"), "finalValue", row.get("lastName"), "changed", false),
                Map.of("label", "Email", "original", row.get("email") == null ? "—" : row.get("email"), "finalValue", row.get("email") == null ? "—" : row.get("email"), "changed", false),
                Map.of("label", "Store ID", "original", row.get("storeId"), "finalValue", row.get("storeId"), "changed", false),
                Map.of("label", "Address", "original", row.get("address") + ", " + row.get("city"), "finalValue", row.get("address") + ", " + row.get("city"), "changed", false)
        );

        model.addAttribute("member", service.memberMetadata());
        model.addAttribute("recordId", id);
        model.addAttribute("recordTitle", row.get("firstName") + " " + row.get("lastName"));
        model.addAttribute("isNew", false);
        model.addAttribute("fields", fields);
        model.addAttribute("related", service.relatedGroups(id));
        return "records";
    }

    // ARCHIVE: Soft-delete customer (active = 0)
    @PostMapping("/workspace/customers/archive/{id}")
    public String archive(@PathVariable Integer id, RedirectAttributes redirectAttributes) {
        service.archiveCustomer(id);
        redirectAttributes.addFlashAttribute("message", "Customer #" + id + " archived.");
        return "redirect:/workspace/customers";
    }

    private void populateFormModel(Model model, String screen, String formTitle, String action,
                                   String submitLabel, Map<String, Object> values, String error) {
        model.addAttribute("member", service.memberMetadata());
        model.addAttribute("screen", screen);
        model.addAttribute("formTitle", formTitle);
        model.addAttribute("action", action);
        model.addAttribute("submitLabel", submitLabel);
        model.addAttribute("formFields", service.formFields());
        model.addAttribute("values", values);
        model.addAttribute("error", error);
    }
}