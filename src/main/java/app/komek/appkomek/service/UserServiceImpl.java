package app.komek.appkomek.service;

import app.komek.appkomek.config.HalykEpayClient;
import app.komek.appkomek.model.dto.*;
import app.komek.appkomek.model.entity.Drug;
import app.komek.appkomek.model.entity.Order;
import app.komek.appkomek.model.entity.Pharmacy;
import app.komek.appkomek.model.entity.User;
import app.komek.appkomek.model.status.OrderStatus;
import app.komek.appkomek.repository.OrderRepo;
import app.komek.appkomek.repository.PharmacyRepo;
import app.komek.appkomek.repository.UserRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepo userRepo;
    private final OrderRepo orderRepo;
    private final PharmacyRepo pharmacyRepo;
    private final HalykEpayClient halykEpayClient;
    @Bean
    public UserDetailsService userDetailsService(){
        return username -> userRepo.findByEmail(username).
                orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }
    @Transactional
    @Override
    public void createOrder(int userId, CreateOrderDto orderDtos) {
        Order order = new Order();
        order.setDrugName(orderDtos.drugName());
        order.setCount(orderDtos.count());
        order.setCreateOrder(LocalDateTime.now());
        order.setOrderStatus(OrderStatus.CREATE);

        User user = userRepo.findById(userId);
        order.setUser(user);

        Pharmacy pharmacy = pharmacyRepo.findByPharmacyName(orderDtos.pharmacyName())
                .orElseThrow(() -> new RuntimeException("Pharmacy not found"));
        order.setPharmacy(pharmacy);

        // Проверяем наличие лекарства
        Drug drug = pharmacy.getWarehouse().getDrugs().stream()
                .filter(d -> d.getName().equals(orderDtos.drugName()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Лекарство не найдено в аптеке"));

        if (drug.getCount() < orderDtos.count()) {
            throw new RuntimeException("Недостаточно лекарства на складе");
        }

        // Сохраняем, чтобы получить ID
        order = orderRepo.save(order);

        // Генерим QR (для информации клиента)
        order.setQrCode(generateQrCode(order.getId()));

        // Генерим access_token (для фронта)
        String accessToken = halykEpayClient.getAccessToken();

        Map<String, Object> response = new HashMap<>();
        response.put("orderId", order.getId());
        response.put("drugName", order.getDrugName());
        response.put("amount", order.getPharmacy()
                .getWarehouse()
                .getDrugs().stream()
                .filter(d -> d.getName().equals(orderDtos.drugName()))
                .findFirst().get().getAmount());
        response.put("terminalId", order.getPharmacy().getTerminalId());
        response.put("accessToken", accessToken);

        orderRepo.save(order);
    }


    private String generateQrCode(int orderId) {
        return "ORDER-" + orderId + "-" + UUID.randomUUID();
    }

    @Override
    public List<OrderDtos> getOrders(int userId) {
        List<Order> orders = orderRepo.findByUserId(userId);
        return toDtoListOrders(orders);
    }

    @Override
    public List<PharmacyDto> getPharmacies() {
        List<Pharmacy> pharmacies = pharmacyRepo.findAll();
        return toDtoListPharmacies(pharmacies);
    }

    @Override
    public PharmacyDto getPharmacy(int pharmacyID) {
        Pharmacy pharmacy = pharmacyRepo.findById(pharmacyID);
        return toDtoPharmacy(pharmacy);
    }

    @Override
    public ProfileDto getProfile(int user_id) {
        User user = userRepo.findById(user_id);
        return toDtoUser(user);
    }

    @Override
    public void editOrder(Integer orderId, EditOrderDto editOrder) {
        Order order = orderRepo.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (editOrder.drugName() != null) {
            order.setDrugName(editOrder.drugName());
        }
        if (editOrder.count() != null) {
            order.setCount(editOrder.count());
        }

        order.setUpdatedAt(LocalDateTime.now());

        orderRepo.save(order);
    }

    @Override
    public void deleteOrder(Integer orderId) {
        Order order = orderRepo.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));
        orderRepo.delete(order);
    }
    @Transactional
    @Override
    public void epayCallback(ParamsDto paramsDto) {
        Order order = orderRepo.findById(Integer.parseInt(paramsDto.invoiceId()));
        if ("success".equals(paramsDto.reason())) {
            order.setOrderStatus(OrderStatus.PAID);
        } else {
            order.setOrderStatus(OrderStatus.FAILED);
        }
        orderRepo.save(order);
    }

    private ProfileDto toDtoUser(User user) {
        return new ProfileDto(
                user.getName(),
                user.getSurName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhotoURL(),
                user.getPhone()
        );
    }

    private List<PharmacyDto> toDtoListPharmacies(List<Pharmacy> pharmacies) {
        return pharmacies.stream()
                .map(this::toDtoPharmacy)
                .toList();
    }

    private PharmacyDto toDtoPharmacy(Pharmacy pharmacy) {
        return new PharmacyDto(
                pharmacy.getPharmacyName(),
                pharmacy.getPharmacyAddress(),
                pharmacy.getPhone(),
                pharmacy.getDescription(),
                pharmacy.getLocation(),
                pharmacy.getPhotoURL()
        );
    }

    private List<OrderDtos> toDtoListOrders(List<Order> orders) {
        return orders.stream()
                .map(this::toDto)
                .toList();
    }

    private OrderDtos toDto(Order order) {
        return new OrderDtos(
                order.getPharmacy().getPharmacyName(),
                order.getPharmacy().getPharmacyAddress(),
                order.getDrugName(),
                order.getCount(),
                order.getUser().getName(),
                order.getUser().getSurName(),
                order.getUser().getLastName(),
                order.getCreateOrder()
        );
    }

}
