import Combine
import CoreLocation
import Foundation
import MapKit

final class LocationService: NSObject, ObservableObject, CLLocationManagerDelegate {
    @Published private(set) var currentCoordinate: GeoPoint?

    private let manager = CLLocationManager()

    override init() {
        super.init()
        manager.delegate = self
    }

    func requestLocation() {
        manager.requestWhenInUseAuthorization()
        manager.requestLocation()
    }

    func openMap(for recommendation: TaskRecommendation) {
        guard let coordinates = recommendation.coordinates else { return }
        let placemark = MKPlacemark(coordinate: CLLocationCoordinate2D(latitude: coordinates.latitude, longitude: coordinates.longitude))
        let mapItem = MKMapItem(placemark: placemark)
        mapItem.name = recommendation.locationText
        mapItem.openInMaps()
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let coordinate = locations.last?.coordinate else { return }
        currentCoordinate = GeoPoint(latitude: coordinate.latitude, longitude: coordinate.longitude)
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        currentCoordinate = nil
    }
}
