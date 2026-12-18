package ro.scd.packagetracking.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.scd.packagetracking.exception.NotFoundException;
import ro.scd.packagetracking.model.Warehouse;
import ro.scd.packagetracking.repository.WarehouseRepository;

import java.util.List;

@RestController
@RequestMapping("/api/warehouses")
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseRepository repository;

    @GetMapping
    public List<Warehouse> all() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public Warehouse one(@PathVariable Long id) {
        return find(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Warehouse create(@Valid @RequestBody Warehouse body) {
        body.setId(null);
        return repository.save(body);
    }

    @PutMapping("/{id}")
    @Transactional
    public Warehouse update(@PathVariable Long id, @Valid @RequestBody Warehouse body) {
        find(id);
        body.setId(id);
        return repository.save(body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        repository.delete(find(id));
    }

    private Warehouse find(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Depozitul " + id + " nu există"));
    }
}
