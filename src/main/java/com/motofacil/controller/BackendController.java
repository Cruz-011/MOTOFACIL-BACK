package com.motofacil.controller;

import com.motofacil.entity.Moto;
import com.motofacil.entity.Node;
import com.motofacil.entity.Patio;
import com.motofacil.repository.MotoRepository;
import com.motofacil.repository.NodeRepository;
import com.motofacil.repository.PatioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class BackendController {

    @Autowired
    private PatioRepository patioRepository;

    @Autowired
    private NodeRepository nodeRepository;

    @Autowired
    private MotoRepository motoRepository;

    // --- Patios ---
    @PostMapping("/patios")
    public Patio createPatio(@RequestBody Patio patio) {
        if (patioRepository.existsByCodigoUnico(patio.getCodigoUnico()))
            throw new RuntimeException("Já existe um pátio com esse código único.");
        return patioRepository.save(patio);
    }

    @GetMapping("/patios")
    public List<Patio> getAllPatios() {
        return patioRepository.findAll();
    }

    // --- Nodes ---
    @PostMapping("/nodes")
    public Node updateNode(@RequestBody Node node) {
        Node existing = nodeRepository.findBySensorID(node.getSensorID());
        if (existing != null) {
            existing.setX(node.getX());
            existing.setY(node.getY());
            return nodeRepository.save(existing);
        }
        return nodeRepository.save(node);
    }

    @GetMapping("/nodes")
    public List<Node> getAllNodes() {
        return nodeRepository.findAll();
    }

    // --- Moto (posição) ---
    @PostMapping("/location")
    public Moto updateMoto(@RequestBody Moto moto) {
        return motoRepository.save(moto);
    }

    @GetMapping("/location")
    public List<Moto> getAllMotos() {
        return motoRepository.findAll();
    }
}
