package app.komek.appkomek.model.dto;

public record WarehouseDto(
         String drugName,
         int count,
         int amount,
         String description,
         String photoURL
) {
}
