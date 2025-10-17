package com.motofacil.controller;

import com.motofacil.entity.Coordenada;
import com.motofacil.entity.Patio;
import com.motofacil.repository.PatioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.PostConstruct;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/patios")
public class PatioController {

    @Autowired
    private PatioRepository patioRepository;

    private final int UDP_PORT = 4210;

    // Guarda posições dos ESPs em tempo real
    private final Map<String, Coordenada> espPositions = new ConcurrentHashMap<>();

    // Guarda RSSI das motos enviadas pelos ESPs
    private final Map<String, Map<String, Integer>> motoRssi = new ConcurrentHashMap<>();

    @PostConstruct
    public void startUdpListener() {
        new Thread(() -> {
            try (DatagramSocket socket = new DatagramSocket(UDP_PORT)) {
                byte[] buffer = new byte[512];
                System.out.println("UDP listener iniciado na porta " + UDP_PORT);

                while (true) {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    socket.receive(packet);

                    String msg = new String(packet.getData(), 0, packet.getLength());
                    processUdpMessage(msg);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    @SuppressWarnings("unchecked")
    private void processUdpMessage(String msg) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            Map<String, Object> json = mapper.readValue(msg, Map.class);

            // Se for pacote de ESP (extremidade)
            if (json.containsKey("sensorID") && json.containsKey("x") && json.containsKey("y")) {
                String sensorID = (String) json.get("sensorID");
                double x = ((Number) json.get("x")).doubleValue();
                double y = ((Number) json.get("y")).doubleValue();

                Coordenada coord = new Coordenada();
                coord.setX(x);
                coord.setY(y);
                coord.setOrder(-1);
                espPositions.put(sensorID, coord);
            }

            // Se for pacote de moto
            if (json.containsKey("motoId") && json.containsKey("espRssi")) {
                String motoId = (String) json.get("motoId");
                List<Integer> espRssiList = (List<Integer>) json.get("espRssi");
                Map<String, Integer> rssiMap = new HashMap<>();
                int i = 0;
                for (String espId : espPositions.keySet()) {
                    if (i < espRssiList.size())
                        rssiMap.put(espId, espRssiList.get(i));
                    i++;
                }
                motoRssi.put(motoId, rssiMap);
            }

        } catch (Exception e) {
            System.out.println("Erro ao processar pacote UDP: " + msg);
            e.printStackTrace();
        }
    }

    // POST para criar pátio
    @PostMapping
    public Patio createPatio(@RequestBody Patio patio) {
        if (patioRepository.existsByCodigoUnico(patio.getCodigoUnico()))
            throw new RuntimeException("Já existe um pátio com esse código único.");

        // Ordena ESPs para definir extremidades do pátio
        List<Coordenada> coordenadasExtremidade = new ArrayList<>(espPositions.values());
        coordenadasExtremidade.sort(Comparator.comparingDouble(Coordenada::getX).thenComparingDouble(Coordenada::getY));

        int order = 0;
        for (Coordenada c : coordenadasExtremidade) c.setOrder(order++);

        patio.setCoordenadasExtremidade(coordenadasExtremidade);

        return patioRepository.save(patio);
    }

    // Calcula posição da moto usando multilateração ponderada via RSSI
    private Coordenada calcularPosicaoMoto(String motoId) {
        Map<String, Integer> rssiMap = motoRssi.get(motoId);
        if (rssiMap == null || rssiMap.isEmpty()) return null;

        double estX = 0, estY = 0, totalWeight = 0;

        for (Map.Entry<String, Integer> entry : rssiMap.entrySet()) {
            String espId = entry.getKey();
            int rssi = entry.getValue();
            Coordenada espCoord = espPositions.get(espId);
            if (espCoord == null) continue;

            double dist = rssiToDistance(rssi);
            double weight = 1.0 / Math.max(dist, 0.1);

            estX += espCoord.getX() * weight;
            estY += espCoord.getY() * weight;
            totalWeight += weight;
        }

        estX /= totalWeight;
        estY /= totalWeight;

        Coordenada pos = new Coordenada();
        pos.setX(estX);
        pos.setY(estY);
        return pos;
    }

    // Conversão RSSI -> distância
    private double rssiToDistance(int rssi) {
        int rssiRef = -45;
        double n = 2.0;
        return Math.pow(10, (rssiRef - rssi) / (10 * n));
    }

    // GET coordenadas em tempo real da moto
    @GetMapping("/moto/{motoId}/pos")
    public Coordenada getPosicaoMoto(@PathVariable String motoId) {
        Coordenada pos = calcularPosicaoMoto(motoId);
        if (pos == null) throw new RuntimeException("Sem dados da moto: " + motoId);
        return pos;
    }

    @GetMapping
    public List<Patio> getAllPatios() {
        return patioRepository.findAll();
    }

    @GetMapping("/{id}")
    public Patio getPatioById(@PathVariable Long id) {
        return patioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pátio não encontrado"));
    }

    @PutMapping("/{id}")
    public Patio updatePatio(@PathVariable Long id, @RequestBody Patio patioDetails) {
        Patio patio = patioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pátio não encontrado"));

        patio.setNome(patioDetails.getNome());
        patio.setEndereco(patioDetails.getEndereco());
        patio.setCodigoUnico(patioDetails.getCodigoUnico());
        patio.setEsp32Central(patioDetails.getEsp32Central());
        patio.setCoordenadasExtremidade(patioDetails.getCoordenadasExtremidade());

        return patioRepository.save(patio);
    }

    @DeleteMapping("/{id}")
    public void deletePatio(@PathVariable Long id) {
        if (!patioRepository.existsById(id))
            throw new RuntimeException("Pátio não encontrado");
        patioRepository.deleteById(id);
    }
}
