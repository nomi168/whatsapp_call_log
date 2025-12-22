class WhatsAppLogModel {
  final int? id;
  final String? source;
  final String? package;
  final String? title;
  final String? recordingVoicePath;
  final String? text;
  final String? raw;
  final String? callType;
  final int? timestamp;

  WhatsAppLogModel({
    this.id,
    this.source,
    this.package,
    this.title,
    this.recordingVoicePath,
    this.text,
    this.raw,
    this.callType,
    this.timestamp,
  });

  factory WhatsAppLogModel.fromJson(Map<String, dynamic> json) {
    return WhatsAppLogModel(
      id:json['id'] as int?,
      source: json['source'] as String?,
      package: json['package'] as String?,
      title: json['title'] as String?,
      recordingVoicePath: json['recording_path'] as String?,
      text: json['text'] as String?,
      raw: json['raw'] as String?,
      callType: json['call_type'] as String?,
      timestamp: json['timestamp'] is int
          ? json['timestamp']
          : int.tryParse(json['timestamp']?.toString() ?? ""),
    );
  }

  Map<String, dynamic> toJson() {
    return {
      'id':id,
      'source': source,
      'package': package,
      'title': title,
      'recording_path':recordingVoicePath,
      'text': text,
      'raw': raw,
      'call_type': callType,
      'timestamp': timestamp,
    };
  }
}
