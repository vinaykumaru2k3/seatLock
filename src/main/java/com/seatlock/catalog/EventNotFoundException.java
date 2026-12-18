package com.seatlock.catalog;

import com.seatlock.platform.web.ApiException;
import org.springframework.http.HttpStatus;

/** No event with this id, or it is a draft that visitors may not see. Both answer 404. */
class EventNotFoundException extends ApiException {

    EventNotFoundException(long eventId) {
        super(HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND", "Event " + eventId + " does not exist.");
    }
}
