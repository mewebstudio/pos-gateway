package com.mewebstudio.pos.model;

/**
 * Address.
 *
 * <p>Represents a billing or shipping address attached to an order.</p>
 * <p>Use the nested {@link Builder} to construct instances.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
public class Address {
    private String name;

    private String company;

    private String email;

    private String phone;

    private String fax;

    private String street;

    private String city;

    private String state;

    private String zip;

    private String country;

    private Address() {
    }

    /**
     * Returns the contact name.
     *
     * @return name, or {@code null} if not set
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the company name.
     *
     * @return company, or {@code null} if not set
     */
    public String getCompany() {
        return company;
    }

    /**
     * Returns the e-mail address.
     *
     * @return e-mail, or {@code null} if not set
     */
    public String getEmail() {
        return email;
    }

    /**
     * Returns the phone number.
     *
     * @return phone, or {@code null} if not set
     */
    public String getPhone() {
        return phone;
    }

    /**
     * Returns the fax number.
     *
     * @return fax, or {@code null} if not set
     */
    public String getFax() {
        return fax;
    }

    /**
     * Returns the street line.
     *
     * @return street, or {@code null} if not set
     */
    public String getStreet() {
        return street;
    }

    /**
     * Returns the city name.
     *
     * @return city, or {@code null} if not set
     */
    public String getCity() {
        return city;
    }

    /**
     * Returns the state or province.
     *
     * @return state, or {@code null} if not set
     */
    public String getState() {
        return state;
    }

    /**
     * Returns the postal / ZIP code.
     *
     * @return zip, or {@code null} if not set
     */
    public String getZip() {
        return zip;
    }

    /**
     * Returns the country (ISO 3166-1 alpha-2 code or full name).
     *
     * @return country, or {@code null} if not set
     */
    public String getCountry() {
        return country;
    }

    /**
     * Builder for {@link Address}.
     */
    public static class Builder {
        private final Address address = new Address();

        /**
         * Sets the contact name.
         *
         * @param name contact name
         * @return this builder
         */
        public Builder name(String name) {
            address.name = name;
            return this;
        }

        /**
         * Sets the company name.
         *
         * @param company company name
         * @return this builder
         */
        public Builder company(String company) {
            address.company = company;
            return this;
        }

        /**
         * Sets the e-mail address.
         *
         * @param email e-mail address
         * @return this builder
         */
        public Builder email(String email) {
            address.email = email;
            return this;
        }

        /**
         * Sets the phone number.
         *
         * @param phone phone number
         * @return this builder
         */
        public Builder phone(String phone) {
            address.phone = phone;
            return this;
        }

        /**
         * Sets the fax number.
         *
         * @param fax fax number
         * @return this builder
         */
        public Builder fax(String fax) {
            address.fax = fax;
            return this;
        }

        /**
         * Sets the street line.
         *
         * @param street street address
         * @return this builder
         */
        public Builder street(String street) {
            address.street = street;
            return this;
        }

        /**
         * Sets the city.
         *
         * @param city city name
         * @return this builder
         */
        public Builder city(String city) {
            address.city = city;
            return this;
        }

        /**
         * Sets the state or province.
         *
         * @param state state or province
         * @return this builder
         */
        public Builder state(String state) {
            address.state = state;
            return this;
        }

        /**
         * Sets the postal / ZIP code.
         *
         * @param zip postal code
         * @return this builder
         */
        public Builder zip(String zip) {
            address.zip = zip;
            return this;
        }

        /**
         * Sets the country.
         *
         * @param country country code or name
         * @return this builder
         */
        public Builder country(String country) {
            address.country = country;
            return this;
        }

        /**
         * Builds the {@link Address} instance.
         *
         * @return address
         */
        public Address build() {
            return address;
        }
    }
}
