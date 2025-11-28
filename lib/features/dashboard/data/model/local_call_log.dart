

class CallLogModel {
  String? source;
  String? number;
  String? callType;
  String? duration;
  int? timestamp;

  CallLogModel({
    this.source,
    this.number,
    this.callType,
    this.duration,
    this.timestamp,
  });

  // Create instance from JSON map
  factory CallLogModel.fromJson(Map<String, dynamic> json) {
    return CallLogModel(
      source: json['source'] as String?,
      number: json['number'] as String?,
      callType: json['call_type'] as String?,
      duration: json['duration'] as String?,
      timestamp: json['timestamp'] != null ? (json['timestamp'] as num).toInt() : null,
    );
  }

  // Convert instance to JSON map
  Map<String, dynamic> toJson() {
    return {
      'source': source,
      'number': number,
      'call_type': callType,
      'duration': duration,
      'timestamp': timestamp,
    };
  }
}

  