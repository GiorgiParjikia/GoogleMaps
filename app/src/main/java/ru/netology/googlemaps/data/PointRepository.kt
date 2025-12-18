package ru.netology.googlemaps.data

class PointRepository(private val dao: PointDao) {

    val points = dao.observeAll()

    suspend fun add(title: String, description: String?, lat: Double, lng: Double) =
        dao.insert(
            PointEntity(
                title = title,
                description = description,
                lat = lat,
                lng = lng
            )
        )

    suspend fun update(point: PointEntity) = dao.update(point)

    suspend fun delete(point: PointEntity) = dao.delete(point)

    suspend fun getById(id: Long) = dao.getById(id)
}
